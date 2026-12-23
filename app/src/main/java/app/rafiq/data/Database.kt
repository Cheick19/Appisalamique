package app.rafiq.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import app.rafiq.domain.Act
import app.rafiq.domain.Prayer
import kotlinx.coroutines.flow.Flow

/** MISSED = reste à rattraper ; passe à MADE_UP une fois rattrapée. */
enum class PrayerStatus { ON_TIME, CONGREGATION, LATE, MISSED, MADE_UP, EXCUSED }

@Entity(primaryKeys = ["epochDay", "prayer"])
data class PrayerLog(val epochDay: Long, val prayer: Prayer, val status: PrayerStatus)

@Entity(primaryKeys = ["epochDay", "act"])
data class ActDone(val epochDay: Long, val act: Act)

/** Prières à rattraper antérieures à l'utilisation de l'application, saisies à la main. */
@Entity
data class Backlog(@PrimaryKey val prayer: Prayer, val count: Int)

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

    /** Une prière rattrapée : on solde d'abord l'ancien retard, puis la plus ancienne prière notée manquée. */
    @Transaction
    open suspend fun makeUpOne(prayer: Prayer) {
        val old = backlogOf(prayer) ?: 0
        if (old > 0) setBacklog(Backlog(prayer, old - 1))
        else oldestMissed(prayer)?.let { setLog(it.copy(status = PrayerStatus.MADE_UP)) }
    }

    /** Fixe le total à rattraper. Il ne peut pas descendre sous les prières notées manquées au journal. */
    @Transaction
    open suspend fun setRemaining(prayer: Prayer, total: Int) {
        setBacklog(Backlog(prayer, (total - missedOf(prayer)).coerceAtLeast(0)))
    }
}

@Database(entities = [PrayerLog::class, ActDone::class, Backlog::class], version = 1)
abstract class RafiqDatabase : RoomDatabase() {
    abstract fun journal(): JournalDao
}
