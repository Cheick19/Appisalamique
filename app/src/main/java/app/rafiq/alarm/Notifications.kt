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
import app.rafiq.data.DayStep
import app.rafiq.domain.Act
import app.rafiq.domain.FastTimes
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerSlot
import app.rafiq.domain.Settings
import app.rafiq.ui.label
import app.rafiq.ui.formatTime
import java.time.Duration
import java.time.Instant

object Notifications {
    const val PRAYER_ID = 1
    private const val SILENT = "prayer_silent"
    private const val SOUND = "prayer_sound"
    private const val ADHAN = "prayer_adhan"
    private const val REMINDER = "invocations"
    private const val PATH = "chemin"
    private val REMINDER_LIFE = Duration.ofHours(4)
    private val STEP_LIFE = Duration.ofHours(12)

    fun createChannels(c: Context) {
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(SILENT, c.getString(R.string.channel_silent), NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(SOUND, c.getString(R.string.channel_sound), NotificationManager.IMPORTANCE_HIGH),
                // Le son est joué par AdhanService, pas par le canal.
                NotificationChannel(ADHAN, c.getString(R.string.channel_adhan), NotificationManager.IMPORTANCE_HIGH)
                    .apply { setSound(null, null) },
                NotificationChannel(PATH, c.getString(R.string.path_title), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(REMINDER, c.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_DEFAULT),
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
        return NotificationCompat.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_mosque)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open(c, null))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (mode == NotificationMode.SILENT) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .apply { if (stop != null) addAction(0, c.getString(R.string.notif_stop), stop).setDeleteIntent(stop) }
            .build()
    }

    /** Prévient selon le mode choisi, en se rabattant sur le son court si l'adhan ne peut pas être joué. [prayer] : null pour un essai. */
    fun announce(c: Context, title: String, body: String, mode: NotificationMode, adhanUri: String?, prayer: Prayer? = null) {
        if (mode == NotificationMode.OFF) return
        val adhan = if (mode == NotificationMode.ADHAN) Adhan.uri(c, adhanUri, prayer) else null
        if (adhan != null && AdhanService.start(c, title, body, adhan)) return
        show(c, build(c, title, body, if (mode == NotificationMode.ADHAN) NotificationMode.SOUND else mode))
    }

    /** Rappel d'invocations : le toucher ouvre la série. Il s'efface seul une fois son moment passé. */
    fun remind(c: Context, act: Act) = remind(c, act, c.getString(act.title), c.getString(R.string.reminder_body), REMINDER_LIFE)

    fun remindSuhur(c: Context, times: FastTimes, s: Settings) = remind(
        c, Act.FAST_RAMADAN, c.getString(R.string.suhur_title),
        c.getString(R.string.suhur_body, formatTime(times.suhurEnd, s.place.zone)), Duration.between(Instant.now(), times.suhurEnd),
    )

    /** Étape du chemin : dit précisément quoi apprendre ou faire. */
    fun remindStep(c: Context, step: DayStep) = remind(
        c, step.act, c.getString(R.string.step_notif, c.getString(step.act.title), step.title), step.detail, STEP_LIFE,
        PATH, if (step.act == Act.LEARN_SURAH) R.drawable.ic_book else R.drawable.ic_school,
    )

    fun remindWeek(c: Context, summary: String) =
        remind(c, Act.WEEK_REVIEW, c.getString(R.string.act_week), summary, STEP_LIFE, PATH, R.drawable.ic_school)

    private fun remind(
        c: Context, act: Act, title: String, body: String, life: Duration,
        channel: String = REMINDER, icon: Int = R.drawable.ic_beads,
    ) = show(
        c,
        NotificationCompat.Builder(c, channel)
            .setSmallIcon(icon)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open(c, act))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(life.toMillis())
            .build(),
        reminderId(act),
    )

    fun cancelReminder(c: Context, act: Act) = NotificationManagerCompat.from(c).cancel(reminderId(act))

    fun reminderId(act: Act) = 100 + act.ordinal

    private fun open(c: Context, act: Act?): PendingIntent {
        val intent = Intent(c, MainActivity::class.java).putExtra(MainActivity.OPEN_ACT, act?.name)
        // Un code par destination : les extras seuls ne distinguent pas deux PendingIntent.
        return PendingIntent.getActivity(
            c, if (act == null) 0 else reminderId(act), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled couvre POST_NOTIFICATIONS
    fun show(c: Context, n: Notification, id: Int = PRAYER_ID) {
        val manager = NotificationManagerCompat.from(c)
        if (manager.areNotificationsEnabled()) manager.notify(id, n)
    }
}
