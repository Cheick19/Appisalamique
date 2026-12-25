package app.rafiq.data

import android.content.Context
import androidx.core.content.edit
import app.rafiq.domain.Act
import app.rafiq.domain.Garden
import app.rafiq.domain.Grove
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private val Act.grove: Grove?
    get() = when (this) {
        Act.MORNING_ADHKAR, Act.EVENING_ADHKAR, Act.SLEEP, Act.FRIDAY_SALAT_NABI -> Grove.FLOWERS
        Act.DUHA, Act.WITR, Act.TARAWIH, Act.EID_PRAYER, Act.LAYLAT_QADR -> Grove.TREES
        Act.QURAN, Act.FRIDAY_KAHF -> Grove.RIVER
        Act.FAST_ARAFAH, Act.FAST_ASHURA, Act.FAST_WHITE_DAY, Act.FAST_WEEKLY, Act.FAST_SHAWWAL, Act.FAST_RAMADAN -> Grove.PALMS
        Act.PRACTICE, Act.FAMILY, Act.ZAKAT_FITR, Act.FRIDAY_GHUSL -> Grove.WORKS
        // Comptés par ce qui a été appris, ou sans rapport avec le jardin.
        Act.LEARN_SURAH, Act.LEARN_LESSON, Act.WEEK_REVIEW -> null
    }

private val Progress.grove
    get() = when (this) {
        Progress.VERSES, Progress.REVIEW -> Grove.RIVER
        Progress.LESSON, Progress.NAME -> Grove.LIGHTS
        Progress.INVOCATION, Progress.ZIKR -> Grove.FLOWERS
        Progress.DEED -> Grove.WORKS
        Progress.OLD_PRAYER -> Grove.TREES
        Progress.OLD_FAST -> Grove.PALMS
    }

/** Une prière manquée ou une dispense ne fait rien pousser, et n'enlève rien. */
fun gardens(prayers: List<PrayerLog>, acts: List<ActDone>, learned: List<Learned>, fasts: List<FastLog>): List<Garden> {
    val days = mutableMapOf<Long, MutableMap<Grove, Int>>()
    fun add(day: Long, grove: Grove?, n: Int) { if (grove != null && n > 0) days.getOrPut(day) { mutableMapOf() }.merge(grove, n, Int::plus) }
    prayers.forEach { if (it.status != PrayerStatus.MISSED && it.status != PrayerStatus.EXCUSED) add(it.epochDay, Grove.TREES, 1) }
    acts.forEach { add(it.epochDay, it.act.grove, 1) }
    learned.forEach { add(it.epochDay, it.kind.grove, it.count) }
    fasts.forEach { if (it.status != FastStatus.TO_MAKE_UP) add(it.epochDay, Grove.PALMS, 1) }
    return Garden.all(days)
}

fun gardenFlow(journal: JournalDao, weeks: WeekDao, fasts: FastDao): Flow<List<Garden>> =
    combine(journal.logsSince(0), journal.allActs(), weeks.allLearned(), fasts.logs(), ::gardens)

/** Ce que la personne a déjà vu de son jardin, pour lui montrer ce qui a poussé depuis. */
class GardenVisit(context: Context) {
    private val saved = context.getSharedPreferences("jardin", Context.MODE_PRIVATE)

    /** Total vu par partie, tous jardins confondus. */
    fun seen(): Map<Grove, Int> = Grove.entries.associateWith { saved.getInt(it.name, 0) }

    /** Jour de la dernière visite, null la première fois. */
    val day get() = saved.getLong("jour", -1).takeIf { it >= 0 }

    fun save(totals: Map<Grove, Int>, day: Long) = saved.edit {
        totals.forEach { (grove, n) -> putInt(grove.name, n) }
        putLong("jour", day)
    }
}

fun List<Garden>.totals() = Grove.entries.associateWith { g -> sumOf { it.counts[g] ?: 0 } }
