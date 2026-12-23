package app.rafiq.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * Moments proposés pour les rappels : [minutes] après [prayer] (avant si négatif),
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
    SUHUR_30(Act.FAST_RAMADAN, Prayer.FAJR, -30),
    SUHUR_45(Act.FAST_RAMADAN, Prayer.FAJR, -45),
    SUHUR_60(Act.FAST_RAMADAN, Prayer.FAJR, -60),
    SUHUR_90(Act.FAST_RAMADAN, Prayer.FAJR, -90),
    BED_2100(Act.SLEEP, null, 21 * 60),
    BED_2130(Act.SLEEP, null, 21 * 60 + 30),
    BED_2200(Act.SLEEP, null, 22 * 60),
    BED_2230(Act.SLEEP, null, 22 * 60 + 30),
    BED_2300(Act.SLEEP, null, 23 * 60),
    BED_2330(Act.SLEEP, null, 23 * 60 + 30),
    BED_0000(Act.SLEEP, null, 0),
    PRACTICE_0700(Act.PRACTICE, null, 7 * 60),
    PRACTICE_0800(Act.PRACTICE, null, 8 * 60),
    PRACTICE_0900(Act.PRACTICE, null, 9 * 60),
    PRACTICE_1000(Act.PRACTICE, null, 10 * 60),
    SURAH_0700(Act.LEARN_SURAH, null, 7 * 60),
    SURAH_1200(Act.LEARN_SURAH, null, 12 * 60),
    SURAH_1700(Act.LEARN_SURAH, null, 17 * 60),
    SURAH_1800(Act.LEARN_SURAH, null, 18 * 60),
    SURAH_1900(Act.LEARN_SURAH, null, 19 * 60),
    SURAH_2100(Act.LEARN_SURAH, null, 21 * 60),
    LESSON_0700(Act.LEARN_LESSON, null, 7 * 60),
    LESSON_1230(Act.LEARN_LESSON, null, 12 * 60 + 30),
    LESSON_1900(Act.LEARN_LESSON, null, 19 * 60),
    LESSON_2000(Act.LEARN_LESSON, null, 20 * 60),
    LESSON_2100(Act.LEARN_LESSON, null, 21 * 60),
    WEEK_0900(Act.WEEK_REVIEW, null, 9 * 60),
    WEEK_1000(Act.WEEK_REVIEW, null, 10 * 60),
    WEEK_1600(Act.WEEK_REVIEW, null, 16 * 60),
    WEEK_2030(Act.WEEK_REVIEW, null, 20 * 60 + 30),
}

object Reminders {
    /** Chemin du jour, dans l'ordre de la journée. */
    val path = listOf(Act.PRACTICE, Act.LEARN_SURAH, Act.LEARN_LESSON)
    val worship = listOf(Act.MORNING_ADHKAR, Act.EVENING_ADHKAR, Act.SLEEP, Act.FAST_RAMADAN)
    val acts = worship + path + Act.WEEK_REVIEW

    /** Un nouveau musulman n'a que les invocations du coucher dans son programme. */
    fun default(act: Act, profile: Profile): ReminderTime? = when (act) {
        Act.MORNING_ADHKAR -> ReminderTime.FAJR_30.takeIf { profile != Profile.NEW_MUSLIM }
        Act.EVENING_ADHKAR -> ReminderTime.ASR_30.takeIf { profile != Profile.NEW_MUSLIM }
        Act.SLEEP -> ReminderTime.BED_2200
        Act.FAST_RAMADAN -> ReminderTime.SUHUR_45
        Act.PRACTICE -> ReminderTime.PRACTICE_0800
        Act.LEARN_SURAH -> ReminderTime.SURAH_1700
        Act.LEARN_LESSON -> ReminderTime.LESSON_2000
        Act.WEEK_REVIEW -> ReminderTime.WEEK_1000
        else -> null
    }

    /** Prochain rappel, ou null s'il est désactivé. */
    fun next(act: Act, now: Instant, s: Settings): Instant? {
        val time = s.reminder(act) ?: return null
        val today = now.atZone(s.place.zone).toLocalDate()
        // Le réveil du souhour ne sonne que pendant le Ramadan, qui peut être loin.
        if (act == Act.FAST_RAMADAN) return Ramadan.currentOrNext(today, s.hijriOffset).let { month ->
            // Le dernier jour, la suite est au Ramadan suivant.
            month.days.asSequence() + Ramadan.currentOrNext(month.days.last().plusDays(1), s.hijriOffset).days
        }
            .filter { it >= today }.mapNotNull { at(time, it, s) }.firstOrNull { it > now }
        if (act == Act.WEEK_REVIEW) return (0L..7L).map(today::plusDays).filter { it.dayOfWeek == DayOfWeek.FRIDAY }
            .mapNotNull { at(time, it, s) }.firstOrNull { it > now }
        return (-1L..1L).mapNotNull { at(time, today.plusDays(it), s) }.firstOrNull { it > now }
    }

    private fun at(time: ReminderTime, date: LocalDate, s: Settings): Instant? =
        if (time.prayer == null) date.atTime(time.minutes / 60, time.minutes % 60).atZone(s.place.zone).toInstant()
        else PrayerCalculator.day(date, s)?.prayers?.get(time.prayer)?.plusSeconds(time.minutes * 60L)
}
