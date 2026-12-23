package app.rafiq.alarm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.rafiq.MainActivity
import app.rafiq.R
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.PrayerSlot
import app.rafiq.domain.Settings
import app.rafiq.ui.label
import app.rafiq.ui.formatTime

object Notifications {
    const val PRAYER_ID = 1
    private const val SILENT = "prayer_silent"
    private const val SOUND = "prayer_sound"
    private const val ADHAN = "prayer_adhan"

    fun createChannels(c: Context) {
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(SILENT, c.getString(R.string.channel_silent), NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(SOUND, c.getString(R.string.channel_sound), NotificationManager.IMPORTANCE_HIGH),
                // Le son est joué par AdhanService, pas par le canal.
                NotificationChannel(ADHAN, c.getString(R.string.channel_adhan), NotificationManager.IMPORTANCE_HIGH)
                    .apply { setSound(null, null) },
            ),
        )
    }

    fun title(c: Context, slot: PrayerSlot, s: Settings): String =
        c.getString(R.string.notif_title, c.getString(slot.prayer.label(slot.date)), formatTime(slot.time, s.place.zone))

    fun build(c: Context, title: String, body: String, mode: NotificationMode, stop: PendingIntent? = null): Notification {
        val channel = when (mode) {
            NotificationMode.ADHAN -> ADHAN
            NotificationMode.SILENT -> SILENT
            else -> SOUND
        }
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_mosque)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (mode == NotificationMode.SILENT) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .apply { if (stop != null) addAction(0, c.getString(R.string.notif_stop), stop).setDeleteIntent(stop) }
            .build()
    }

    /** Prévient selon le mode choisi, en se rabattant sur le son court si l'adhan ne peut pas être joué. */
    fun announce(c: Context, title: String, body: String, mode: NotificationMode, adhanUri: String?) {
        if (mode == NotificationMode.OFF) return
        if (mode == NotificationMode.ADHAN && adhanUri != null && AdhanService.start(c, title, body, adhanUri)) return
        show(c, build(c, title, body, if (mode == NotificationMode.ADHAN) NotificationMode.SOUND else mode))
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled couvre POST_NOTIFICATIONS
    fun show(c: Context, n: Notification) {
        val manager = NotificationManagerCompat.from(c)
        if (manager.areNotificationsEnabled()) manager.notify(PRAYER_ID, n)
    }
}
