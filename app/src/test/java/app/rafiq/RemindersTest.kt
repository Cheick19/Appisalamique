package app.rafiq

import app.rafiq.domain.Act
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Profile
import app.rafiq.domain.ReminderTime
import app.rafiq.domain.Reminders
import app.rafiq.domain.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RemindersTest {
    private val date = LocalDate.of(2026, 12, 23)
    private val settings = Settings(onboarded = true)
    private val zone = settings.place.zone
    private fun at(hour: Int, minute: Int = 0) = date.atTime(hour, minute).atZone(zone).toInstant()

    @Test fun `morning and evening follow the prayers`() {
        val prayers = PrayerCalculator.day(date, settings)!!.prayers
        val noon = at(12)
        val tomorrow = PrayerCalculator.day(date.plusDays(1), settings)!!.prayers
        assertEquals(prayers.getValue(Prayer.ASR).plusSeconds(1800), Reminders.next(Act.EVENING_ADHKAR, noon, settings))
        assertEquals(tomorrow.getValue(Prayer.FAJR).plusSeconds(1800), Reminders.next(Act.MORNING_ADHKAR, noon, settings))
    }

    @Test fun `bedtime is a clock time and moves to the next day once passed`() {
        assertEquals(at(22), Reminders.next(Act.SLEEP, at(21, 59), settings))
        assertEquals(at(22).plusSeconds(86_400), Reminders.next(Act.SLEEP, at(22), settings))
        val midnight = settings.copy(reminders = mapOf(Act.SLEEP to ReminderTime.BED_0000))
        assertEquals(at(0).plusSeconds(86_400), Reminders.next(Act.SLEEP, at(23), midnight))
    }

    @Test fun `the week review comes on fridays only`() {
        val friday = LocalDate.of(2026, 12, 25).atTime(10, 0).atZone(zone)
        assertEquals(friday.toInstant(), Reminders.next(Act.WEEK_REVIEW, at(12), settings))
        assertEquals(friday.toInstant(), Reminders.next(Act.WEEK_REVIEW, friday.minusSeconds(1).toInstant(), settings))
        assertEquals(friday.plusWeeks(1).toInstant(), Reminders.next(Act.WEEK_REVIEW, friday.toInstant(), settings))
    }

    @Test fun `profile sets the defaults, the user has the last word`() {
        val beginner = settings.copy(profile = Profile.NEW_MUSLIM)
        assertNull(beginner.reminder(Act.MORNING_ADHKAR))
        assertEquals(ReminderTime.BED_2200, beginner.reminder(Act.SLEEP))
        assertNull(settings.copy(reminders = mapOf(Act.SLEEP to null)).reminder(Act.SLEEP))
    }
}
