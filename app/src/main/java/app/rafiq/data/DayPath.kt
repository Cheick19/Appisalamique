package app.rafiq.data

import android.content.Context
import app.rafiq.R
import app.rafiq.domain.Act
import app.rafiq.domain.Memo
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.nextToMemorize
import app.rafiq.rafiq
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/** Une bonne habitude à vivre dans la journée. */
data class Practice(
    val id: String, val title: String, val body: String, val source: String, val image: String, val recitations: List<Recitation>,
)

/** Relues et corrigées dans assets/pratiques.json, sans toucher au code. */
class Practices private constructor(val reviewed: Boolean, val list: List<Practice>) {
    fun of(day: LocalDate) = list[Math.floorMod(day.toEpochDay(), list.size.toLong()).toInt()]

    companion object {
        @Volatile private var loaded: Practices? = null

        fun load(context: Context): Practices = loaded ?: JSONObject(context.asset("pratiques.json")).let { root ->
            val recitations = context.recitations()
            Practices(root.getBoolean("reviewed"), root.getJSONArray("practices").objects().map {
                Practice(
                    it.getString("id"), it.getString("title"), it.getString("body"), it.getString("source"), it.getString("image"),
                    it.getJSONArray("recite").strings().map(recitations::getValue),
                )
            }).also { loaded = it }
        }
    }
}

/** Une étape du chemin du jour. [surah] ou [lesson] : ce qu'elle ouvre. */
data class DayStep(val act: Act, val title: String, val detail: String, val surah: Int? = null, val lesson: String? = null)

/** Ce qu'il y a à apprendre aujourd'hui, selon l'avancée réelle : la même réponse pour l'accueil et les notifications. */
suspend fun Context.daySteps(now: Instant = Instant.now()): List<DayStep> {
    val app = rafiq
    val settings = app.settings.current()
    val practice = Practices.load(this).of(PrayerCalculator.worshipDate(now, settings))
    return listOf(
        surahStep(app.memos.all().first().map { it.toMemo() }, now.atZone(settings.place.zone).toLocalDate()),
        lessonStep(app.settings.lessonsDone.first(), now.atZone(settings.place.zone).toLocalDate()),
        DayStep(Act.PRACTICE, practice.title, practice.body.substringBefore(". ").removeSuffix(".") + "."),
    )
}

private fun Context.surahStep(memos: List<Memo>, today: LocalDate): DayStep {
    val memo = nextToMemorize(memos, today)
    val surah = surahs().first { it.id == memo.surah }
    val (title, detail) = when {
        memo.review != null -> getString(R.string.step_review, surah.name) to getString(R.string.memo_review_card_d)
        memo.verses > 0 -> getString(R.string.step_verse, memo.verses + 1, surah.name) to
            getString(R.string.memo_progress, memo.verses, surah.verseCount)
        else -> getString(R.string.step_start, surah.name) to getString(R.string.step_start_d)
    }
    return DayStep(Act.LEARN_SURAH, title, detail, surah = surah.id)
}

private suspend fun Context.lessonStep(done: Set<String>, today: LocalDate): DayStep {
    val course = Course.load(this)
    // Le parcours terminé, on revoit une leçon par jour.
    val lesson = course.next(done) ?: course.lessons[Math.floorMod(today.toEpochDay(), course.lessons.size.toLong()).toInt()]
    return DayStep(Act.LEARN_LESSON, lesson.title, lesson.summary, lesson = lesson.id)
}
