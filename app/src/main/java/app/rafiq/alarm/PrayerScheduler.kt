package app.rafiq.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.rafiq.domain.Act
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Reminders
import app.rafiq.domain.Settings
import java.time.Instant

/**
 * Programme la prochaine occurrence de chaque prière et de chaque rappel d'invocations. Chaque alarme reprogramme l'ensemble :
 * si l'une est perdue, les autres relancent la suite.
 */
object PrayerScheduler {
    fun canBeExact(c: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun schedule(c: Context, s: Settings, now: Instant = Instant.now()) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        for (prayer in Prayer.entries) {
            val slot = if (s.onboarded && s.notification(prayer) != NotificationMode.OFF) {
                PrayerCalculator.nextOf(prayer, now, s)
            } else null
            alarms.replace(c, pending(c, prayer, slot?.time), slot?.time)
        }
        for (act in Reminders.acts) {
            val time = if (s.onboarded) Reminders.next(act, now, s) else null
            alarms.replace(c, pending(c, act, time), time)
        }
    }

    private fun AlarmManager.replace(c: Context, intent: PendingIntent, time: Instant?) {
        cancel(intent)
        if (time == null) return
        if (canBeExact(c)) setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.toEpochMilli(), intent)
        else setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.toEpochMilli(), intent)
    }

    private fun pending(c: Context, act: Act, time: Instant?): PendingIntent {
        val intent = Intent(c, ReminderReceiver::class.java)
            .setAction("app.rafiq.REMINDER")
            .putExtra(ReminderReceiver.ACT, act.name)
            .putExtra(ReminderReceiver.TIME, time?.toEpochMilli() ?: 0L)
        return PendingIntent.getBroadcast(
            c, act.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun pending(c: Context, prayer: Prayer, time: Instant?): PendingIntent {
        val intent = Intent(c, PrayerAlarmReceiver::class.java)
            .setAction("app.rafiq.PRAYER")
            .putExtra(PrayerAlarmReceiver.PRAYER, prayer.name)
            .putExtra(PrayerAlarmReceiver.TIME, time?.toEpochMilli() ?: 0L)
        return PendingIntent.getBroadcast(
            c, prayer.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
