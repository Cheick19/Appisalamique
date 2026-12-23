package app.rafiq

import app.rafiq.domain.Cities
import app.rafiq.domain.HighLatitude
import app.rafiq.domain.Method
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.School
import app.rafiq.domain.Settings
import app.rafiq.ui.angleTo
import app.rafiq.ui.formatDuration
import app.rafiq.ui.formatTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

class PrayerCalculatorTest {
    private fun city(name: String) = Cities.all.first { it.name == name }
    private fun at(name: String, method: Method = Method.forCountry(city(name).country)) =
        Settings(place = city(name), method = method)
    private fun instant(s: Settings, text: String) = LocalDateTime.parse(text).atZone(s.place.zone).toInstant()

    @Test fun `prayers are in order everywhere, all year`() {
        for (place in Cities.all) for (week in 0L..52L) {
            val s = Settings(place = place, method = Method.forCountry(place.country))
            val d = PrayerCalculator.day(LocalDate.of(2026, 1, 1).plusWeeks(week), s)!!
            val order = listOf(d.prayers.getValue(Prayer.FAJR), d.sunrise) + d.slots.drop(1).map { it.time }
            assertEquals("${place.name} ${d.date}", order.sorted(), order)
            // Fajr, lever et Dhuhr tombent bien le jour demandé, dans le fuseau du lieu.
            order.take(3).forEach { assertEquals(place.name, d.date, it.atZone(place.zone).toLocalDate()) }
        }
    }

    @Test fun `solar noon matches an independent formula`() {
        // Équation du temps (approximation usuelle) : contrôle longitude et fuseau de chaque ville.
        val date = LocalDate.of(2026, 4, 15) // équation du temps proche de zéro
        for (place in Cities.all) {
            val s = Settings(place = place)
            val utcMinutes = PrayerCalculator.day(date, s)!!.prayers.getValue(Prayer.DHUHR).epochSecond / 60.0 % 1440
            val expected = ((720 - place.longitude * 4) % 1440 + 1440) % 1440
            assertTrue("${place.name}: $utcMinutes / $expected", Math.abs(utcMinutes - expected) < 4)
        }
    }

    @Test fun `hanafi asr is later, other schools agree`() {
        val date = LocalDate.of(2026, 3, 1)
        val asr = School.entries.associateWith {
            PrayerCalculator.day(date, at("Bamako").copy(school = it))!!.prayers.getValue(Prayer.ASR)
        }
        assertEquals(asr[School.MALIKI], asr[School.SHAFII])
        assertEquals(asr[School.MALIKI], asr[School.HANBALI])
        assertTrue(asr.getValue(School.HANAFI) > asr.getValue(School.MALIKI))
    }

    @Test fun `isha after midnight still belongs to the previous day`() {
        val s = at("Paris")
        val now = instant(s, "2026-06-21T00:30")
        assertEquals(LocalDate.of(2026, 6, 20), PrayerCalculator.worshipDate(now, s))
        val current = PrayerCalculator.current(now, s)!!
        assertEquals(Prayer.ISHA to LocalDate.of(2026, 6, 20), current.prayer to current.date)
        assertEquals(Prayer.FAJR, PrayerCalculator.next(now, s)!!.prayer)
    }

    @Test fun `next prayer rolls over to tomorrow's fajr`() {
        val s = at("Dakar")
        val next = PrayerCalculator.next(instant(s, "2026-12-31T23:00"), s)!!
        assertEquals(Prayer.FAJR to LocalDate.of(2027, 1, 1), next.prayer to next.date)
        assertEquals(Prayer.ASR, PrayerCalculator.nextOf(Prayer.ASR, instant(s, "2026-12-31T23:00"), s)!!.prayer)
    }

    @Test fun `the same day always gives the same times`() {
        val days = (1..20).map { Thread.sleep(1); PrayerCalculator.day(LocalDate.of(2026, 5, 5), at("Dakar")) }
        assertEquals(1, days.toSet().size)
    }

    @Test fun `adjustments shift one prayer only`() {
        val s = at("Alger")
        val date = LocalDate.of(2026, 5, 5)
        val before = PrayerCalculator.day(date, s)!!
        val after = PrayerCalculator.day(date, s.copy(adjustments = mapOf(Prayer.MAGHRIB to 3)))!!
        assertEquals(Duration.ofMinutes(3), Duration.between(before.prayers[Prayer.MAGHRIB], after.prayers[Prayer.MAGHRIB]))
        assertEquals(before.prayers - Prayer.MAGHRIB, after.prayers - Prayer.MAGHRIB)
    }

    @Test fun `umm al-qura isha is 120 minutes after maghrib in ramadan`() {
        val s = at("La Mecque")
        fun gap(d: LocalDate) = PrayerCalculator.day(d, s)!!.prayers.let { Duration.between(it[Prayer.MAGHRIB], it[Prayer.ISHA]).toMinutes() }
        assertEquals(120, gap(LocalDate.of(2026, 3, 1)))
        assertEquals(90, gap(LocalDate.of(2026, 5, 1)))
    }

    @Test fun `polar day has no times instead of crashing`() {
        val s = Settings(place = Cities.default.copy(latitude = 69.65, longitude = 18.96))
        for (rule in HighLatitude.entries) assertNull(PrayerCalculator.day(LocalDate.of(2026, 6, 21), s.copy(highLatitude = rule)))
        assertNull(PrayerCalculator.next(instant(s, "2026-06-21T12:00"), s))
    }

    @Test fun `qibla direction`() {
        assertEquals(119.0, PrayerCalculator.qibla(city("Paris")), 1.0)
        assertEquals(58.5, PrayerCalculator.qibla(city("New York")), 1.0)
        assertEquals(295.0, PrayerCalculator.qibla(city("Jakarta")), 1.0)
    }

    @Test fun `turning takes the short way round`() {
        assertEquals(20.0, angleTo(10.0, 350.0), 1e-9)
        assertEquals(-20.0, angleTo(350.0, 10.0), 1e-9)
        assertEquals(0.0, angleTo(119.0, 119.0), 1e-9)
    }

    @Test fun `formatting and search`() {
        assertEquals("1 h 05", formatDuration(Duration.ofMinutes(65)))
        assertEquals("2 h", formatDuration(Duration.ofSeconds(7190)))
        assertEquals("07:05", formatTime(instant(at("Paris"), "2026-01-01T07:05"), city("Paris").zone))
        assertEquals(listOf("Saint-Étienne"), Cities.search("saint etienne").map { it.name })
    }
}
