package app.rafiq.domain

import java.time.Instant
import java.time.LocalDate

/** Un mois de Ramadan, selon le calendrier de l'application (décalage de l'utilisateur compris). */
data class Ramadan(val year: Int, val days: List<LocalDate>) {
    val start get() = days.first()
    operator fun contains(date: LocalDate) = date in days.first()..days.last()
    fun dayNumber(date: LocalDate) = (date.toEpochDay() - start.toEpochDay()).toInt() + 1

    companion object {
        /** Le Ramadan en cours à cette date, sinon le prochain. */
        fun currentOrNext(date: LocalDate, offset: Int): Ramadan = from(generateSequence(date) { it.plusDays(1) }, offset)

        /** Le Ramadan en cours à cette date, sinon le dernier. */
        fun currentOrLast(date: LocalDate, offset: Int): Ramadan = from(generateSequence(date) { it.minusDays(1) }, offset)

        private fun from(dates: Sequence<LocalDate>, offset: Int): Ramadan {
            fun inside(d: LocalDate) = Hijri.of(d, offset).isRamadan
            val any = dates.first(::inside)
            val start = generateSequence(any) { it.minusDays(1) }.takeWhile(::inside).last()
            return Ramadan(Hijri.of(any, offset).year, generateSequence(start) { it.plusDays(1) }.takeWhile(::inside).toList())
        }
    }
}

/** Fin du souhour (Fajr) et iftar (Maghrib) du jour de jeûne [date]. */
data class FastTimes(val date: LocalDate, val suhurEnd: Instant, val iftar: Instant) {
    companion object {
        fun of(date: LocalDate, s: Settings) = PrayerCalculator.day(date, s)?.prayers?.let {
            FastTimes(date, it.getValue(Prayer.FAJR), it.getValue(Prayer.MAGHRIB))
        }

        /** Jeûne en cours ou à venir : après l'iftar, celui du lendemain. null hors du Ramadan. */
        fun next(now: Instant, s: Settings): FastTimes? {
            val today = now.atZone(s.place.zone).toLocalDate()
            val times = of(today, s)?.let { if (now < it.iftar) it else of(today.plusDays(1), s) }
            return times?.takeIf { Hijri.of(it.date, s.hijriOffset).isRamadan }
        }
    }
}
