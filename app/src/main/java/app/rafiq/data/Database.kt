package app.rafiq.data

import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import app.rafiq.domain.Act
import app.rafiq.domain.Memo
import app.rafiq.domain.Prayer
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** MISSED = reste à rattraper ; passe à MADE_UP une fois rattrapée. */
enum class PrayerStatus { ON_TIME, CONGREGATION, LATE, MISSED, MADE_UP, EXCUSED }

@Entity(primaryKeys = ["epochDay", "prayer"])
data class PrayerLog(val epochDay: Long, val prayer: Prayer, val status: PrayerStatus)

@Entity(primaryKeys = ["epochDay", "act"])
data class ActDone(val epochDay: Long, val act: Act)

/** Prières à rattraper antérieures à l'utilisation de l'application, saisies à la main. */
@Entity
data class Backlog(@PrimaryKey val prayer: Prayer, val count: Int)

/** TO_MAKE_UP passe à MADE_UP une fois rattrapé. FED : jour remplacé par un repas donné à un pauvre. */
enum class FastStatus { FASTED, TO_MAKE_UP, MADE_UP, FED }

@Entity
data class FastLog(@PrimaryKey val epochDay: Long, val status: FastStatus)

/** Jours de jeûne à rattraper saisis à la main. Une seule ligne. */
@Entity
data class FastBacklog(val count: Int, @PrimaryKey val id: Int = 0)

/** Sourate apprise par cœur, voir [app.rafiq.domain.Memo]. [review] : jour de la prochaine révision. */
@Entity
data class MemoRow(@PrimaryKey val surah: Int, val verses: Int, val level: Int, val review: Long?) {
    fun toMemo() = Memo(surah, verses, level, review?.let(LocalDate::ofEpochDay))
}

/** Invocation apprise par cœur : [parts] morceaux sus. Suit les mêmes règles qu'une sourate. */
@Entity
data class TextMemoRow(@PrimaryKey val text: String, val parts: Int, val level: Int, val review: Long?) {
    fun toMemo() = Memo(0, parts, level, review?.let(LocalDate::ofEpochDay))
}

data class MissedCount(val prayer: Prayer, val count: Int)

@Dao
abstract class JournalDao {
    @Query("SELECT * FROM PrayerLog WHERE epochDay >= :from")
    abstract fun logsSince(from: Long): Flow<List<PrayerLog>>

    @Upsert
    abstract suspend fun setLog(log: PrayerLog)

    @Query("DELETE FROM PrayerLog WHERE epochDay = :day AND prayer = :prayer")
    abstract suspend fun clearLog(day: Long, prayer: Prayer)

    @Query("SELECT * FROM ActDone WHERE epochDay = :day")
    abstract fun actsOn(day: Long): Flow<List<ActDone>>

    @Query("SELECT * FROM ActDone WHERE epochDay >= :from AND act IN (:acts)")
    abstract fun actsSince(from: Long, acts: List<Act>): Flow<List<ActDone>>

    @Query("SELECT * FROM ActDone")
    abstract fun allActs(): Flow<List<ActDone>>

    @Upsert
    abstract suspend fun addAct(done: ActDone)

    @Query("DELETE FROM ActDone WHERE epochDay = :day AND act = :act")
    abstract suspend fun removeAct(day: Long, act: Act)

    @Query("SELECT * FROM Backlog")
    abstract fun backlog(): Flow<List<Backlog>>

    @Query("SELECT prayer, COUNT(*) AS count FROM PrayerLog WHERE status = 'MISSED' GROUP BY prayer")
    abstract fun missedCounts(): Flow<List<MissedCount>>

    @Query("SELECT count FROM Backlog WHERE prayer = :prayer")
    protected abstract suspend fun backlogOf(prayer: Prayer): Int?

    @Query("SELECT COUNT(*) FROM PrayerLog WHERE status = 'MISSED' AND prayer = :prayer")
    protected abstract suspend fun missedOf(prayer: Prayer): Int

    @Upsert
    protected abstract suspend fun setBacklog(b: Backlog)

    @Query("SELECT * FROM PrayerLog WHERE status = 'MISSED' AND prayer = :prayer ORDER BY epochDay LIMIT 1")
    protected abstract suspend fun oldestMissed(prayer: Prayer): PrayerLog?

    /** Une prière rattrapée : on solde d'abord l'ancien retard, puis la plus ancienne prière notée manquée. Vrai pour l'ancien retard. */
    @Transaction
    open suspend fun makeUpOne(prayer: Prayer): Boolean {
        val old = backlogOf(prayer) ?: 0
        if (old > 0) setBacklog(Backlog(prayer, old - 1))
        else oldestMissed(prayer)?.let { setLog(it.copy(status = PrayerStatus.MADE_UP)) }
        return old > 0
    }

    /** Fixe le total à rattraper. Il ne peut pas descendre sous les prières notées manquées au journal. */
    @Transaction
    open suspend fun setRemaining(prayer: Prayer, total: Int) {
        setBacklog(Backlog(prayer, (total - missedOf(prayer)).coerceAtLeast(0)))
    }
}

@Dao
abstract class FastDao {
    @Query("SELECT * FROM FastLog")
    abstract fun logs(): Flow<List<FastLog>>

    @Query("SELECT count FROM FastBacklog")
    abstract fun backlog(): Flow<Int?>

    @Upsert
    abstract suspend fun setLog(log: FastLog)

    @Query("DELETE FROM FastLog WHERE epochDay = :day")
    abstract suspend fun clearLog(day: Long)

    @Upsert
    protected abstract suspend fun setBacklog(b: FastBacklog)

    @Query("SELECT count FROM FastBacklog")
    protected abstract suspend fun backlogNow(): Int?

    @Query("SELECT * FROM FastLog WHERE status = 'TO_MAKE_UP' ORDER BY epochDay")
    protected abstract suspend fun missed(): List<FastLog>

    /** Un jour rattrapé : même règle que pour les prières, l'ancien retard d'abord. */
    @Transaction
    open suspend fun makeUpOne(): Boolean {
        val old = backlogNow() ?: 0
        if (old > 0) setBacklog(FastBacklog(old - 1))
        else missed().firstOrNull()?.let { setLog(it.copy(status = FastStatus.MADE_UP)) }
        return old > 0
    }

    @Transaction
    open suspend fun setRemaining(total: Int) = setBacklog(FastBacklog((total - missed().size).coerceAtLeast(0)))
}

@Dao
interface MemoDao {
    @Query("SELECT * FROM MemoRow")
    fun all(): Flow<List<MemoRow>>

    @Upsert
    suspend fun save(row: MemoRow)

    @Query("SELECT * FROM TextMemoRow")
    fun texts(): Flow<List<TextMemoRow>>

    @Upsert
    suspend fun saveText(row: TextMemoRow)

    @Query("DELETE FROM TextMemoRow WHERE text = :text")
    suspend fun forgetText(text: String)
}

@Database(
    entities = [
        PrayerLog::class, ActDone::class, Backlog::class, FastLog::class, FastBacklog::class, MemoRow::class,
        Learned::class, WeekGoal::class, TextMemoRow::class,
    ],
    version = 5, autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3), AutoMigration(3, 4), AutoMigration(4, 5)],
)
abstract class RafiqDatabase : RoomDatabase() {
    abstract fun journal(): JournalDao
    abstract fun fasts(): FastDao
    abstract fun memos(): MemoDao
    abstract fun weeks(): WeekDao
}
