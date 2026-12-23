package app.rafiq

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import app.rafiq.alarm.PrayerAlarmReceiver
import app.rafiq.alarm.PrayerScheduler
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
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

@RunWith(RobolectricTestRunner::class)
class AlarmTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val settings = Settings(onboarded = true)

    @Test fun `schedules each enabled prayer once`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        PrayerScheduler.schedule(app, settings)
        PrayerScheduler.schedule(app, settings)
        assertEquals(5, alarms.scheduledAlarms.size)
        assertEquals(5, alarms.scheduledAlarms.map { it.triggerAtMs }.filter { it > System.currentTimeMillis() }.toSet().size)

        PrayerScheduler.schedule(app, settings.copy(notifications = mapOf(Prayer.FAJR to NotificationMode.OFF)))
        assertEquals(4, alarms.scheduledAlarms.size)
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
        assertEquals(5, alarms.scheduledAlarms.size)

        fire(Instant.now())
        assertNotNull(manager.getNotification(1))
    }

    private companion object { const val ACTION = "app.rafiq.PRAYER" }

    private fun fire(time: Instant) {
        app.sendBroadcast(
            Intent(ACTION).setPackage(app.packageName)
                .putExtra(PrayerAlarmReceiver.PRAYER, "ASR").putExtra(PrayerAlarmReceiver.TIME, time.toEpochMilli()),
        )
        shadowOf(app.mainLooper).idle()
        Thread.sleep(1500) // le récepteur termine sur un autre thread
        shadowOf(app.mainLooper).idle()
    }
}
