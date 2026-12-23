package app.rafiq.domain

import java.time.Instant
import java.time.LocalDate

/**
 * Moments proposés pour les rappels d'invocations : [minutes] après [prayer],
 * ou, sans prière, heure fixe en minutes depuis minuit.
 * Le nom des entrées est stocké dans les réglages : ne pas les renommer.
 */
enum class ReminderTime(val act: Act, val prayer: Prayer?, val minutes: Int) {
    FAJR_15(Act.MORNING_ADHKAR, Prayer.FAJR, 15),
    FAJR_30(Act.MORNING_ADHKAR, Prayer.FAJR, 30),
    FAJR_60(Act.MORNING_ADHKAR, Prayer.FAJR, 60),
    ASR_30(Act.EVENING_ADHKAR, Prayer.ASR, 30),
    ASR_60(Act.EVENING_ADHKAR, Prayer.ASR, 60),
    MAGHRIB_20(Act.EVENING_ADHKAR, Prayer.MAGHRIB, 20),
    BED_2100(Act.SLEEP, null, 21 * 60),
    BED_2130(Act.SLEEP, null, 21 * 60 + 30),
    BED_2200(Act.SLEEP, null, 22 * 60),
    BED_2230(Act.SLEEP, null, 22 * 60 + 30),
    BED_2300(Act.SLEEP, null, 23 * 60),
    BED_2330(Act.SLEEP, null, 23 * 60 + 30),
    BED_0000(Act.SLEEP, null, 0),
}

object Reminders {
    val acts = listOf(Act.MORNING_ADHKAR, Act.EVENING_ADHKAR, Act.SLEEP)

    /** Un nouveau musulman n'a que les invocations du coucher dans son programme. */
    fun default(act: Act, profile: Profile): ReminderTime? = when (act) {
        Act.MORNING_ADHKAR -> ReminderTime.FAJR_30.takeIf { profile != Profile.NEW_MUSLIM }
        Act.EVENING_ADHKAR -> ReminderTime.ASR_30.takeIf { profile != Profile.NEW_MUSLIM }
        Act.SLEEP -> ReminderTime.BED_2200
        else -> null
    }

    /** Prochain rappel, ou null s'il est désactivé. */
    fun next(act: Act, now: Instant, s: Settings): Instant? {
        val time = s.reminder(act) ?: return null
        val today = now.atZone(s.place.zone).toLocalDate()
        return (-1L..1L).mapNotNull { at(time, today.plusDays(it), s) }.firstOrNull { it > now }
    }

    private fun at(time: ReminderTime, date: LocalDate, s: Settings): Instant? =
        if (time.prayer == null) date.atTime(time.minutes / 60, time.minutes % 60).atZone(s.place.zone).toInstant()
        else PrayerCalculator.day(date, s)?.prayers?.get(time.prayer)?.plusSeconds(time.minutes * 60L)
}
