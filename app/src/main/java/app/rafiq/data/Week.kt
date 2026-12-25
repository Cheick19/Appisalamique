package app.rafiq.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import app.rafiq.R
import app.rafiq.domain.Act
import app.rafiq.domain.Goal
import app.rafiq.domain.GoalKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** Le nom des entrées est stocké en base : ne pas les renommer. */
enum class Progress { VERSES, REVIEW, LESSON, NAME, INVOCATION, ZIKR, DEED, OLD_PRAYER, OLD_FAST }

/** Ce qui a été appris, jour par jour. [item] : numéro de la sourate, nom de la leçon, du texte, du zikr… [count] : versets ajoutés, ou nombre de fois. */
@Entity(primaryKeys = ["epochDay", "kind", "item"])
data class Learned(val epochDay: Long, val kind: Progress, val item: String, val count: Int)

/** Objectif choisi pour la semaine qui commence le vendredi [week]. */
@Entity
data class WeekGoal(@PrimaryKey val week: Long, val kind: GoalKind, val target: Int)

@Dao
abstract class WeekDao {
    @Query("SELECT * FROM PrayerLog WHERE epochDay BETWEEN :from AND :to")
    protected abstract fun prayers(from: Long, to: Long): Flow<List<PrayerLog>>

    @Query("SELECT * FROM ActDone WHERE epochDay BETWEEN :from AND :to")
    protected abstract fun acts(from: Long, to: Long): Flow<List<ActDone>>

    @Query("SELECT * FROM Learned WHERE epochDay BETWEEN :from AND :to")
    protected abstract fun learned(from: Long, to: Long): Flow<List<Learned>>

    @Query("SELECT * FROM WeekGoal WHERE week = :week")
    protected abstract fun goal(week: Long): Flow<WeekGoal?>

    /** Semaine commençant le vendredi [start]. */
    fun week(start: LocalDate): Flow<WeekStats> {
        val (from, to) = start.toEpochDay() to start.toEpochDay() + 6
        return combine(prayers(from, to), acts(from, to), learned(from, to), goal(from)) { prayers, acts, learned, goal ->
            WeekStats(
                prayers.groupingBy { it.status }.eachCount(), acts.groupingBy { it.act }.eachCount(),
                learned.filter { it.kind == Progress.VERSES }.groupBy({ it.item.toInt() }, { it.count }).mapValues { it.value.sum() },
                learned.filter { it.kind == Progress.REVIEW }.map { it.item.toInt() }.toSet(),
                learned.filter { it.kind == Progress.LESSON }.map { it.item }.toSet(),
                goal?.let { Goal(it.kind, it.target) },
            )
        }
    }

    @Upsert
    abstract suspend fun setGoal(goal: WeekGoal)

    @Query("DELETE FROM WeekGoal WHERE week = :week")
    abstract suspend fun removeGoal(week: Long)

    @Query("SELECT * FROM Learned")
    abstract fun allLearned(): Flow<List<Learned>>

    @Upsert
    abstract suspend fun setLearned(row: Learned)

    @Query("DELETE FROM Learned WHERE kind = :kind AND item = :item")
    abstract suspend fun unlearn(kind: Progress, item: String)

    /** Ajoute [n] à ce qui est déjà noté ce jour-là. */
    @Transaction
    open suspend fun addLearned(day: Long, kind: Progress, item: String, n: Int = 1) =
        setLearned(Learned(day, kind, item, n + (countOf(day, kind, item) ?: 0)))

    @Query("SELECT count FROM Learned WHERE epochDay = :day AND kind = :kind AND item = :item")
    protected abstract suspend fun countOf(day: Long, kind: Progress, item: String): Int?

    @Query("SELECT * FROM MemoRow WHERE surah = :surah")
    protected abstract suspend fun memo(surah: Int): MemoRow?

    @Upsert
    protected abstract suspend fun setMemo(row: MemoRow)

    @Query("DELETE FROM MemoRow WHERE surah = :surah")
    protected abstract suspend fun removeMemo(surah: Int)

    @Query("DELETE FROM Learned WHERE kind IN ('VERSES', 'REVIEW') AND item = :surah")
    protected abstract suspend fun removeLearned(surah: String)

    /** Enregistre l'avancée d'une sourate et note ce qui est nouveau à la date [day]. */
    @Transaction
    open suspend fun saveMemo(row: MemoRow, day: Long) {
        val before = memo(row.surah)
        setMemo(row)
        val item = row.surah.toString()
        val added = row.verses - (before?.verses ?: 0)
        if (added > 0) setLearned(Learned(day, Progress.VERSES, item, added + (countOf(day, Progress.VERSES, item) ?: 0)))
        else if (row != before) setLearned(Learned(day, Progress.REVIEW, item, 1))
    }

    /** Une sourate remise à zéro sera apprise de nouveau : ses versets ne doivent pas compter deux fois. */
    @Transaction
    open suspend fun forgetMemo(surah: Int) {
        removeMemo(surah)
        removeLearned(surah.toString())
    }
}

/** [verses] : versets appris par sourate. [reviews] : sourates révisées. [lessons] : leçons suivies. */
data class WeekStats(
    val prayers: Map<PrayerStatus, Int> = emptyMap(), val acts: Map<Act, Int> = emptyMap(), val verses: Map<Int, Int> = emptyMap(),
    val reviews: Set<Int> = emptySet(), val lessons: Set<String> = emptySet(), val goal: Goal? = null,
) {
    /** Les prières à rattraper et les dispenses ne sont pas des prières accomplies. */
    val prayed = prayers.filterKeys { it != PrayerStatus.MISSED && it != PrayerStatus.EXCUSED }.values.sum()
    val versesLearned = verses.values.sum()
    val invocations = SERIES.sumOf { acts[it] ?: 0 }
    val quranDays = acts[Act.QURAN] ?: 0

    fun done(kind: GoalKind): Int = when (kind) {
        GoalKind.ON_TIME -> (prayers[PrayerStatus.ON_TIME] ?: 0) + (prayers[PrayerStatus.CONGREGATION] ?: 0)
        GoalKind.VERSES -> versesLearned
        GoalKind.LESSONS -> lessons.size
        GoalKind.PRACTICE -> acts[Act.PRACTICE] ?: 0
    }

    val isEmpty = prayers.isEmpty() && verses.isEmpty() && reviews.isEmpty() && lessons.isEmpty() &&
        invocations == 0 && quranDays == 0 && done(GoalKind.PRACTICE) == 0

    private companion object { val SERIES = listOf(Act.MORNING_ADHKAR, Act.EVENING_ADHKAR, Act.SLEEP) }
}

/** Une phrase pour la notification du vendredi. */
fun Context.weekSummary(week: WeekStats): String {
    val parts = listOf(
        R.plurals.week_prayers to week.prayed, R.plurals.week_verses to week.versesLearned,
        R.plurals.week_lessons to week.lessons.size, R.plurals.week_practices to week.done(GoalKind.PRACTICE),
    ).filter { it.second > 0 }.joinToString(", ") { (id, n) -> resources.getQuantityString(id, n, n) }
    return if (parts.isEmpty()) getString(R.string.week_notif_empty) else getString(R.string.week_notif, parts)
}
