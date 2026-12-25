package app.rafiq.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.rafiq.domain.Settings
import app.rafiq.domain.weekOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** À part des réglages, pour pouvoir tout effacer d'un coup. */
internal val Context.usageStore by preferencesDataStore("usage")

/** Parties comptées, ouvertes ou non. « Comment allez-vous ? » n'y est pas, exprès. Le nom est enregistré : ne pas renommer. */
enum class Part { PRAYER_TIMES, PRAYER_GUIDE, QURAN, MEMORIZE, INVOCATIONS, TASBIH, COURSE, NAMES, TRACKING, WEEK, GARDEN, RAMADAN, HAJJ, QIBLA }

/** Ce qui est compté sur une semaine. */
data class UsageWeek(val start: Long, val days: Set<Long> = emptySet(), val parts: Set<Part> = emptySet()) {
    internal fun encode() = "$start|${days.joinToString(",")}|${parts.joinToString(",") { it.name }}"

    companion object {
        internal fun decode(text: String): UsageWeek? = text.split("|").takeIf { it.size == 3 }?.let { (start, days, parts) ->
            UsageWeek(
                start.toLongOrNull() ?: return null, days.split(",").mapNotNull { it.toLongOrNull() }.toSet(),
                parts.split(",").mapNotNull { name -> Part.entries.firstOrNull { it.name == name } }.toSet(),
            )
        }
    }
}

/** [consent] : null tant que la personne n'a pas répondu. [since] : première semaine comptée. */
data class Usage(
    val consent: Boolean? = null, val since: Long? = null, val current: UsageWeek? = null, val last: UsageWeek? = null,
    val question: Int = 0, val askFrom: Long? = null,
)

/**
 * Le résumé d'une semaine : tout ce qu'il contient, et rien d'autre. Aucun identifiant, ni date de jour, ni ville.
 * L'ancienneté et les leçons sont des tranches, pour ne pas désigner quelqu'un.
 */
data class UsageReport(
    val version: String, val week: LocalDate, val days: Int, val parts: List<Part>, val seniority: IntRange, val lessons: IntRange,
    val profile: String, val country: String,
)

fun Usage.report(week: UsageWeek, settings: Settings, lessons: Int, version: String): UsageReport {
    fun slice(n: Int, vararg slices: IntRange) = slices.first { n in it }
    val age = ((week.start - (since ?: week.start)) / 7).toInt() + 1
    return UsageReport(
        version, LocalDate.ofEpochDay(week.start), week.days.size, week.parts.sorted(),
        slice(maxOf(age, 1), 1..1, 2..4, 5..12, 13..Int.MAX_VALUE), slice(lessons, 0..0, 1..5, 6..20, 21..Int.MAX_VALUE),
        settings.profile.name, settings.place.country,
    )
}

/**
 * Statistiques facultatives, gardées sur le téléphone. L'application ne contient aucun envoi :
 * le jour où il y en aura un, il faudra redemander l'accord (docs/STATISTIQUES.md).
 */
class UsageStore(private val context: Context) {
    val usage: Flow<Usage> = context.usageStore.data.map { p ->
        Usage(
            p[CONSENT], p[SINCE], p[CURRENT]?.let(UsageWeek::decode), p[LAST]?.let(UsageWeek::decode),
            p[QUESTION] ?: 0, p[ASK_FROM],
        )
    }

    /** Refuser, ou changer d'avis, efface tout ce qui a été compté. */
    suspend fun setConsent(yes: Boolean) {
        context.usageStore.edit {
            if (!yes) listOf(SINCE, CURRENT, LAST).forEach { key -> it.remove(key) }
            it[CONSENT] = yes
        }
    }

    /** Note un jour d'utilisation et la partie ouverte. Sans accord, rien n'est écrit. */
    suspend fun note(day: LocalDate, part: Part?) {
        context.usageStore.edit {
            if (it[CONSENT] != true) return@edit
            val start = weekOf(day).toEpochDay()
            val old = it[CURRENT]?.let(UsageWeek::decode)
            if (old != null && old.start != start) it[LAST] = old.encode()
            val week = old?.takeIf { w -> w.start == start } ?: UsageWeek(start)
            if (it[SINCE] == null) it[SINCE] = start
            it[CURRENT] = week.copy(days = week.days + day.toEpochDay(), parts = week.parts + setOfNotNull(part)).encode()
        }
    }

    /** Première question après une semaine : il faut avoir essayé pour avoir un avis. */
    suspend fun planQuestion(day: LocalDate) {
        context.usageStore.edit { if (it[ASK_FROM] == null) it[ASK_FROM] = day.toEpochDay() + 7 }
    }

    /** Répondue ou remise à plus tard : une autre question, dans un mois. */
    suspend fun nextQuestion(day: LocalDate) {
        context.usageStore.edit { it[QUESTION] = (it[QUESTION] ?: 0) + 1; it[ASK_FROM] = day.toEpochDay() + 30 }
    }

    private companion object {
        val CONSENT = booleanPreferencesKey("consent")
        val SINCE = longPreferencesKey("since")
        val CURRENT = stringPreferencesKey("current")
        val LAST = stringPreferencesKey("last")
        val QUESTION = intPreferencesKey("question")
        val ASK_FROM = longPreferencesKey("ask_from")
    }
}
