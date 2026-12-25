package app.rafiq.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.content.res.ResourcesCompat
import app.rafiq.MainActivity
import app.rafiq.R
import app.rafiq.alarm.PrayerScheduler
import app.rafiq.alarm.async
import app.rafiq.data.DayStep
import app.rafiq.data.daySteps
import app.rafiq.domain.DayTimes
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.PrayerSlot
import app.rafiq.domain.Settings
import app.rafiq.rafiq
import app.rafiq.ui.formatTime
import app.rafiq.ui.label
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant

/** Ce que le widget montre à un moment donné. [step] est null quand le chemin du jour est fini. */
data class WidgetDay(val settings: Settings, val next: PrayerSlot?, val times: DayTimes?, val verse: WidgetVerse?, val step: DayStep?)

suspend fun Context.widgetDay(now: Instant = Instant.now()): WidgetDay {
    val settings = rafiq.settings.current()
    val day = PrayerCalculator.worshipDate(now, settings)
    val done = rafiq.journal.actsOn(day.toEpochDay()).first().map { it.act }
    val next = PrayerCalculator.next(now, settings)
    return WidgetDay(
        settings, next, next?.let { PrayerCalculator.day(it.date, settings) }, VerseOfDay.load(this, day), daySteps(now).firstOrNull { it.act !in done },
    )
}

/** Widget de l'écran d'accueil : il montre plus ou moins de choses selon la place qu'on lui donne. */
open class DayWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TICK) async { refresh(context) } else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = async { refresh(context) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = async { refresh(context) }

    companion object {
        private const val TICK = "app.rafiq.WIDGET"

        private fun ids(c: Context, manager: AppWidgetManager) =
            listOf(DayWidget::class.java, PrayerWidget::class.java).flatMap { manager.getAppWidgetIds(ComponentName(c, it)).toList() }

        /** À appeler quand quelque chose a changé. Ne fait rien si aucun widget n'est posé. */
        suspend fun refresh(c: Context, now: Instant = Instant.now()) {
            val manager = AppWidgetManager.getInstance(c) ?: return
            val alarms = c.getSystemService(AlarmManager::class.java)
            val tick = PendingIntent.getBroadcast(
                c, 0, Intent(c, DayWidget::class.java).setAction(TICK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val ids = ids(c, manager)
            if (ids.isEmpty()) return alarms.cancel(tick)
            val day = c.widgetDay(now)
            ids.forEach { manager.updateAppWidget(it, views(c, day, manager.getAppWidgetOptions(it), now)) }
            // Prochain changement : une prière, ou le lever du soleil. Sans réveiller le téléphone : personne ne regarde un écran éteint.
            val change = listOfNotNull(day.next?.time, day.times?.sunrise).filter { it > now }.minOrNull() ?: now.plus(Duration.ofHours(6))
            if (PrayerScheduler.canBeExact(c)) alarms.setExact(AlarmManager.RTC, change.toEpochMilli(), tick)
            else alarms.set(AlarmManager.RTC, change.toEpochMilli(), tick)
        }

        /** Une présentation pour le téléphone debout, une pour le téléphone couché. */
        private fun views(c: Context, day: WidgetDay, size: Bundle, now: Instant): RemoteViews {
            fun of(width: String, height: String) =
                widgetViews(c, day, size.getInt(width).takeIf { it > 0 } ?: 250, size.getInt(height).takeIf { it > 0 } ?: 110, now)
            return RemoteViews(
                of(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
                of(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            )
        }
    }
}

/** Le même, proposé en petit dans la liste des widgets. */
class PrayerWidget : DayWidget()

private val names = listOf(R.id.name1, R.id.name2, R.id.name3, R.id.name4, R.id.name5)
private val hours = listOf(R.id.time1, R.id.time2, R.id.time3, R.id.time4, R.id.time5)
private val cells = listOf(R.id.cell1, R.id.cell2, R.id.cell3, R.id.cell4, R.id.cell5)

@DrawableRes
private fun sky(next: PrayerSlot?, times: DayTimes?, now: Instant) = when (next?.prayer) {
    null, Prayer.FAJR -> R.drawable.widget_night
    Prayer.DHUHR -> if (times != null && now < times.sunrise) R.drawable.widget_dawn else R.drawable.widget_day
    Prayer.ASR -> R.drawable.widget_day
    Prayer.MAGHRIB -> R.drawable.widget_sunset
    Prayer.ISHA -> R.drawable.widget_evening
}

/** [width] et [height] en dp. */
fun widgetViews(c: Context, day: WidgetDay, width: Int, height: Int, now: Instant = Instant.now()): RemoteViews {
    val small = width < 200
    val v = RemoteViews(c.packageName, if (small) R.layout.widget_small else R.layout.widget_day)
    v.setInt(android.R.id.background, "setBackgroundResource", sky(day.next, day.times, now))
    v.setOnClickPendingIntent(android.R.id.background, c.openApp("HOME"))

    val next = day.next
    if (!day.settings.onboarded || next == null || day.times == null) {
        v.setViewVisibility(R.id.content, View.GONE)
        v.setViewVisibility(R.id.message, View.VISIBLE)
        v.setTextViewText(R.id.message, c.getString(if (day.settings.onboarded) R.string.widget_no_times else R.string.widget_start))
        return v
    }
    val zone = day.settings.place.zone
    v.setTextViewText(R.id.prayer, c.getString(next.prayer.label(next.date)))
    v.setTextViewText(R.id.time, formatTime(next.time, zone))
    // Le téléphone fait avancer ce décompte tout seul.
    v.setChronometer(R.id.left, SystemClock.elapsedRealtime() + Duration.between(now, next.time).toMillis(), c.getString(R.string.widget_in), true)
    v.setChronometerCountDown(R.id.left, true)
    if (small) return v
    v.setTextViewText(R.id.place, c.getString(R.string.widget_next, day.settings.place.name))

    // La taille du texte choisie sur le téléphone compte dans la place disponible.
    val scale = c.resources.configuration.fontScale
    var free = height - 28 - (54 * scale).toInt()
    fun fits(need: Float, view: Int): Boolean {
        val ok = free >= need * scale
        if (ok) free -= (need * scale).toInt()
        v.setViewVisibility(view, if (ok) View.VISIBLE else View.GONE)
        return ok
    }
    if (fits(56f, R.id.times)) day.times.slots.forEachIndexed { i, slot ->
        val on = slot.prayer == next.prayer
        v.setTextViewText(names[i], c.getString(slot.prayer.label(slot.date)))
        v.setTextViewText(hours[i], formatTime(slot.time, zone))
        v.setInt(cells[i], "setBackgroundResource", if (on) R.drawable.widget_next else 0)
        listOf(names[i], hours[i]).forEach { v.setTextColor(it, if (on) Color.rgb(0x2A, 0x1B, 0) else Color.WHITE) }
    }
    if (fits(60f, R.id.step)) {
        v.setTextViewText(R.id.step_label, day.step?.let { c.getString(it.act.title) } ?: c.getString(R.string.path_title))
        v.setTextViewText(R.id.step_title, day.step?.title ?: c.getString(R.string.path_all_done))
        v.setImageViewResource(R.id.step_icon, if (day.step == null) R.drawable.widget_done else R.drawable.widget_go)
        v.setOnClickPendingIntent(R.id.step, c.openApp("STEP") { putExtra(MainActivity.OPEN_ACT, day.step?.act?.name) })
    }
    // Un verset n'est jamais coupé : s'il ne tient pas, il n'est pas montré.
    day.verse?.let { verse ->
        val inside = c.px((width - 32).toFloat())
        val french = StaticLayout.Builder.obtain(verse.french, 0, verse.french.length, TextPaint().apply { textSize = c.sp(14f) }, inside)
            .setLineSpacing(0f, 1.1f).build().height / c.resources.displayMetrics.density
        val need = french + 26 * scale + 12
        val shown = free >= need
        v.setViewVisibility(R.id.verse, if (shown) View.VISIBLE else View.GONE)
        if (!shown) return@let
        v.setTextViewText(R.id.french, verse.french)
        v.setTextViewText(R.id.source, c.getString(R.string.widget_source, verse.surah, verse.place.surah, verse.place.verse))
        v.setOnClickPendingIntent(R.id.verse, c.openApp("VERSE") { putExtra(MainActivity.OPEN_VERSE, "${verse.place.surah}:${verse.place.verse}") })
        val arabic = c.arabic(verse.arabic, inside)
        val room = free - need >= arabic.height / c.resources.displayMetrics.density + 6
        v.setViewVisibility(R.id.arabic, if (room) View.VISIBLE else View.GONE)
        if (room) { v.setImageViewBitmap(R.id.arabic, arabic); v.setContentDescription(R.id.arabic, verse.arabic) }
    }
    return v
}

private fun Context.px(dp: Float) = (dp * resources.displayMetrics.density).toInt()
private fun Context.sp(size: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, resources.displayMetrics)

/** Un widget ne peut pas charger la police du Coran partout : le verset est dessiné. */
private fun Context.arabic(text: String, width: Int): Bitmap {
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = sp(21f)
        typeface = ResourcesCompat.getFont(this@arabic, R.font.amiri_quran) ?: Typeface.DEFAULT
    }
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    return Bitmap.createBitmap(width, layout.height, Bitmap.Config.ARGB_8888).also { layout.draw(Canvas(it)) }
}

/** Une action par destination : les extras seuls ne distinguent pas deux PendingIntent. */
private fun Context.openApp(where: String, more: Intent.() -> Unit = {}): PendingIntent = PendingIntent.getActivity(
    this, 0, Intent(this, MainActivity::class.java).setAction("app.rafiq.WIDGET_$where").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).apply(more),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)
