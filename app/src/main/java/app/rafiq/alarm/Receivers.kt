package app.rafiq.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.rafiq.R
import app.rafiq.data.daySteps
import app.rafiq.data.weekSummary
import app.rafiq.domain.Act
import app.rafiq.domain.FastTimes
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.PrayerSlot
import app.rafiq.domain.Reminders
import app.rafiq.domain.weekOf
import app.rafiq.rafiq
import app.rafiq.widget.DayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

internal fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try { block() } finally { result.finish() }
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = Prayer.entries.firstOrNull { it.name == intent.getStringExtra(PRAYER) } ?: return
        val time = Instant.ofEpochMilli(intent.getLongExtra(TIME, 0))
        async {
            val s = context.rafiq.settings.current()
            PrayerScheduler.schedule(context, s)
            // Une alarme très en retard (téléphone figé) annoncerait une heure fausse.
            if (Duration.between(time, Instant.now()) < MAX_DELAY) {
                val slot = PrayerSlot(prayer, time.atZone(s.place.zone).toLocalDate(), time)
                Notifications.announce(
                    context, Notifications.title(context, slot, s), context.getString(R.string.notif_body),
                    s.notification(prayer), s.adhanUri,
                )
            }
        }
    }

    companion object {
        const val PRAYER = "prayer"
        const val TIME = "time"
        private val MAX_DELAY = Duration.ofMinutes(20)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val act = Reminders.acts.firstOrNull { it.name == intent.getStringExtra(ACT) } ?: return
        val time = Instant.ofEpochMilli(intent.getLongExtra(TIME, 0))
        async {
            val s = context.rafiq.settings.current()
            PrayerScheduler.schedule(context, s)
            if (Duration.between(time, Instant.now()) > MAX_DELAY) return@async
            val today = PrayerCalculator.worshipDate(time, s).toEpochDay()
            val done = context.rafiq.journal.actsOn(today).first().any { it.act == act }
            if (done) return@async
            if (act == Act.FAST_RAMADAN) {
                // Après le Fajr, ce rappel n'a plus de sens.
                FastTimes.next(time, s)?.takeIf { Instant.now() < it.suhurEnd }?.let { Notifications.remindSuhur(context, it, s) }
            } else if (act in Reminders.path) {
                context.daySteps(time).first { it.act == act }.let { Notifications.remindStep(context, it) }
            } else if (act == Act.WEEK_REVIEW) {
                val finished = weekOf(PrayerCalculator.worshipDate(time, s)).minusWeeks(1)
                Notifications.remindWeek(context, context.weekSummary(context.rafiq.weeks.week(finished).first()))
            } else Notifications.remind(context, act)
        }
    }

    companion object {
        const val ACT = "act"
        const val TIME = "time"
        private val MAX_DELAY = Duration.ofHours(1)
    }
}

/** Les alarmes disparaissent au redémarrage et deviennent fausses si l'heure change. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        async {
            PrayerScheduler.schedule(context, context.rafiq.settings.current())
            DayWidget.refresh(context)
        }
}
