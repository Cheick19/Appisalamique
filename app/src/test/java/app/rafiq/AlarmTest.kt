package app.rafiq

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import app.rafiq.alarm.Notifications
import app.rafiq.alarm.PrayerAlarmReceiver
import app.rafiq.alarm.PrayerScheduler
import app.rafiq.alarm.ReminderReceiver
import app.rafiq.data.ActDone
import app.rafiq.data.MemoRow
import app.rafiq.domain.Act
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Reminders
import app.rafiq.domain.Settings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class AlarmTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val settings = Settings(onboarded = true)

    @Test fun `schedules each enabled prayer and reminder once`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        PrayerScheduler.schedule(app, settings)
        PrayerScheduler.schedule(app, settings)
        assertEquals(12, alarms.scheduledAlarms.size)
        assertEquals(12, alarms.scheduledAlarms.map { it.triggerAtMs }.filter { it > System.currentTimeMillis() }.toSet().size)

        PrayerScheduler.schedule(app, settings.copy(notifications = mapOf(Prayer.FAJR to NotificationMode.OFF)))
        assertEquals(11, alarms.scheduledAlarms.size)
        PrayerScheduler.schedule(app, settings.copy(reminders = Reminders.acts.associateWith { null }))
        assertEquals(5, alarms.scheduledAlarms.size)
        PrayerScheduler.schedule(app, settings.copy(onboarded = false))
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test fun `alarm notifies and reschedules, but a stale one stays quiet`() {
        shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        runBlocking { app.rafiq.settings.update { settings } }
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        // Robolectric ne livre pas les intentions explicites aux récepteurs sans filtre.
        app.registerReceiver(PrayerAlarmReceiver(), IntentFilter(ACTION), Context.RECEIVER_NOT_EXPORTED)

        fire(Instant.now().minusSeconds(3600))
        assertNull(manager.getNotification(1))
        assertEquals(12, alarms.scheduledAlarms.size)

        fire(Instant.now())
        assertNotNull(manager.getNotification(1))
    }

    @Test fun `reminder opens its series and stays quiet once the act is done`() {
        shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        val act = Act.SLEEP
        val today = PrayerCalculator.worshipDate(Instant.now(), settings).toEpochDay()
        runBlocking {
            app.rafiq.settings.update { settings }
            app.rafiq.journal.addAct(ActDone(today, act))
        }
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        app.registerReceiver(ReminderReceiver(), IntentFilter(REMINDER), Context.RECEIVER_NOT_EXPORTED)
        val id = Notifications.reminderId(act)
        val fire = { time: Instant ->
            send(Intent(REMINDER).putExtra(ReminderReceiver.ACT, act.name).putExtra(ReminderReceiver.TIME, time.toEpochMilli()))
        }

        fire(Instant.now())
        assertNull(manager.getNotification(id))

        runBlocking { app.rafiq.journal.removeAct(today, act) }
        fire(Instant.now().minusSeconds(2 * 3600))
        assertNull(manager.getNotification(id))

        fire(Instant.now())
        val opened = shadowOf(manager.getNotification(id).contentIntent).savedIntent
        assertEquals(act.name, opened.getStringExtra(MainActivity.OPEN_ACT))
    }

    @Test fun `the day path says what to learn`() {
        shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        runBlocking {
            app.rafiq.settings.update { settings }
            app.rafiq.memos.save(MemoRow(1, 7, 1, LocalDate.now().plusDays(3).toEpochDay()))
            app.rafiq.memos.save(MemoRow(114, 2, 0, null))
        }
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        app.registerReceiver(ReminderReceiver(), IntentFilter(REMINDER), Context.RECEIVER_NOT_EXPORTED)
        send(Intent(REMINDER).putExtra(ReminderReceiver.ACT, Act.LEARN_SURAH.name).putExtra(ReminderReceiver.TIME, System.currentTimeMillis()))
        val shown = manager.getNotification(Notifications.reminderId(Act.LEARN_SURAH))
        assertEquals("Sourate du jour : Apprendre An-Nas, verset 3", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(Act.LEARN_SURAH.name, shadowOf(shown.contentIntent).savedIntent.getStringExtra(MainActivity.OPEN_ACT))
    }

    private companion object {
        const val ACTION = "app.rafiq.PRAYER"
        const val REMINDER = "app.rafiq.REMINDER"
    }

    private fun fire(time: Instant) = send(
        Intent(ACTION).putExtra(PrayerAlarmReceiver.PRAYER, "ASR").putExtra(PrayerAlarmReceiver.TIME, time.toEpochMilli()),
    )

    private fun send(intent: Intent) {
        app.sendBroadcast(intent.setPackage(app.packageName))
        shadowOf(app.mainLooper).idle()
        Thread.sleep(1500) // le récepteur termine sur un autre thread
        shadowOf(app.mainLooper).idle()
    }
}
