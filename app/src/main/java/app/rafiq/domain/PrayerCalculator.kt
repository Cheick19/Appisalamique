package app.rafiq.domain

import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.Qibla
import com.batoulapps.adhan.data.DateComponents
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Date

object PrayerCalculator {

    /** Renvoie null quand le soleil ne se lève ou ne se couche pas ce jour-là (régions polaires). */
    fun day(date: LocalDate, s: Settings): DayTimes? {
        val m = s.method
        // Umm al-Qura : Isha 90 min après Maghrib, 120 min pendant le Ramadan.
        val interval = if (m == Method.UMM_AL_QURA && Hijri.of(date, s.hijriOffset).isRamadan) 120 else m.ishaMinutes
        val params = CalculationParameters(m.fajrAngle, m.ishaAngle).apply {
            ishaInterval = interval
            madhab = if (s.school == School.HANAFI) Madhab.HANAFI else Madhab.SHAFI
            highLatitudeRule = when (s.highLatitude) {
                HighLatitude.MIDDLE_OF_NIGHT -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
                HighLatitude.SEVENTH_OF_NIGHT -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
                HighLatitude.TWILIGHT_ANGLE -> HighLatitudeRule.TWILIGHT_ANGLE
            }
            adjustments.fajr = s.adjustment(Prayer.FAJR)
            adjustments.dhuhr = s.adjustment(Prayer.DHUHR)
            adjustments.asr = s.adjustment(Prayer.ASR)
            adjustments.maghrib = s.adjustment(Prayer.MAGHRIB)
            adjustments.isha = s.adjustment(Prayer.ISHA)
        }
        val t = PrayerTimes(
            Coordinates(s.place.latitude, s.place.longitude),
            DateComponents(date.year, date.monthValue, date.dayOfMonth),
            params,
        )
        return DayTimes(
            date = date,
            sunrise = t.sunrise?.toMinute() ?: return null,
            prayers = mapOf(
                Prayer.FAJR to (t.fajr?.toMinute() ?: return null),
                Prayer.DHUHR to (t.dhuhr?.toMinute() ?: return null),
                Prayer.ASR to (t.asr?.toMinute() ?: return null),
                Prayer.MAGHRIB to (t.maghrib?.toMinute() ?: return null),
                Prayer.ISHA to (t.isha?.toMinute() ?: return null),
            ),
        )
    }

    /** La bibliothèque laisse les millisecondes de l'horloge dans ses résultats : deux calculs identiques différeraient. */
    private fun Date.toMinute(): Instant = toInstant().truncatedTo(ChronoUnit.MINUTES)

    private fun slotsAround(now: Instant, s: Settings): List<PrayerSlot> {
        val today = now.atZone(s.place.zone).toLocalDate()
        return (-1L..1L).mapNotNull { day(today.plusDays(it), s) }.flatMap { it.slots }.sortedBy { it.time }
    }

    fun current(now: Instant, s: Settings): PrayerSlot? = slotsAround(now, s).lastOrNull { it.time <= now }

    fun next(now: Instant, s: Settings): PrayerSlot? = slotsAround(now, s).firstOrNull { it.time > now }

    fun nextOf(prayer: Prayer, now: Instant, s: Settings): PrayerSlot? =
        slotsAround(now, s).firstOrNull { it.prayer == prayer && it.time > now }

    /**
     * Journée de culte : elle dure jusqu'au Fajr, pour pouvoir encore noter
     * le Isha de la veille après minuit.
     */
    fun worshipDate(now: Instant, s: Settings): LocalDate {
        val today = now.atZone(s.place.zone).toLocalDate()
        val fajr = day(today, s)?.prayers?.get(Prayer.FAJR) ?: return today
        return if (now < fajr) today.minusDays(1) else today
    }

    /** Début du dernier tiers de la nuit, entre Maghrib et le Fajr suivant. */
    fun lastThirdOfNight(date: LocalDate, s: Settings): Instant? {
        val maghrib = day(date, s)?.prayers?.get(Prayer.MAGHRIB) ?: return null
        val fajr = day(date.plusDays(1), s)?.prayers?.get(Prayer.FAJR) ?: return null
        return maghrib.plusSeconds(Duration.between(maghrib, fajr).seconds * 2 / 3)
    }

    /** Direction de la Kaaba en degrés depuis le nord géographique. */
    fun qibla(place: Place): Double = Qibla(Coordinates(place.latitude, place.longitude)).direction
}
