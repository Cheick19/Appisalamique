package app.rafiq.domain

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** Date hégirienne selon le calendrier Umm al-Qura, avec un décalage manuel de ±2 jours. */
data class Hijri(val day: Int, val month: Int, val year: Int) {
    val isRamadan get() = month == 9
    val isEidFitr get() = month == 10 && day == 1
    val isEidAdha get() = month == 12 && day == 10
    val isFastingForbidden get() = isEidFitr || (month == 12 && day in 10..13)

    companion object {
        fun of(date: LocalDate, offset: Int = 0): Hijri {
            val h = HijrahDate.from(date.plusDays(offset.toLong()))
            return Hijri(h[ChronoField.DAY_OF_MONTH], h[ChronoField.MONTH_OF_YEAR], h[ChronoField.YEAR])
        }
    }
}
