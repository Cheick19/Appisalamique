package app.rafiq

import android.app.AlarmManager
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.ActDone
import app.rafiq.data.Quran
import app.rafiq.domain.Act
import app.rafiq.domain.Cities
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Settings
import app.rafiq.widget.DayWidget
import app.rafiq.widget.PrayerWidget
import app.rafiq.widget.VerseOfDay
import app.rafiq.widget.WidgetDay
import app.rafiq.widget.widgetDay
import app.rafiq.widget.widgetViews
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "fr-w400dp-h860dp-xhdpi")
class WidgetTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val settings = Settings(onboarded = true, place = Cities.all.first { it.name == "Bamako" })
    private val date = LocalDate.of(2026, 3, 11)
    private fun at(time: String) = date.atTime(time.substringBefore(':').toInt(), time.substringAfter(':').toInt()).atZone(settings.place.zone).toInstant()

    private fun draw(day: WidgetDay, width: Int, height: Int, now: Instant, name: String? = null): View {
        val view = widgetViews(app, day, width, height, now).apply(app, FrameLayout(app))
        val (w, h) = width * 2 to height * 2
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        if (name != null) {
            val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            File("build/screens/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return view
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun View.shows(id: Int) = findViewById<View>(id)?.visibility == View.VISIBLE

    private fun day(now: Instant) = runBlocking { app.rafiq.settings.update { settings }; app.widgetDay(now) }

    @Test fun `it says the next prayer and shows more when there is room`() {
        val now = at("14:10")
        val day = day(now)
        val slot = PrayerCalculator.next(now, settings)!!
        assertEquals(Prayer.ASR, slot.prayer)
        val large = draw(day, 344, 400, now, "widget-grand")
        assertEquals("Asr", large.text(R.id.prayer))
        assertTrue(large.text(R.id.left).startsWith("dans 1:"))
        assertTrue(listOf(R.id.times, R.id.verse, R.id.arabic, R.id.step).all { large.shows(it) })
        val middle = draw(day, 344, 210, now, "widget-moyen")
        assertTrue(middle.shows(R.id.times) && middle.shows(R.id.step))
        val strip = draw(day, 344, 90, now, "widget-bande")
        assertFalse(strip.shows(R.id.times) || strip.shows(R.id.step) || strip.shows(R.id.verse))
        assertEquals("Asr", draw(day, 150, 150, now, "widget-petit").text(R.id.prayer))
        listOf("03:00", "06:00", "17:30", "19:00").forEachIndexed { i, t -> draw(day(at(t)), 344, 400, at(t), "widget-ciel-$i") }
    }

    /** Rien n'est écrasé ni coupé, quels que soient le verset, la taille et la grosseur du texte. */
    private fun everythingFits() {
        val now = at("14:10")
        val base = day(now)
        for (i in VerseOfDay.places.indices) {
            val day = base.copy(verse = runBlocking { VerseOfDay.load(app, date.plusDays(i.toLong())) })
            for (width in listOf(230, 300, 380)) for (height in 60..560 step 25) {
                val view = draw(day, width, height, now)
                val content = view.findViewById<View>(R.id.content)
                for (id in listOf(R.id.times, R.id.verse, R.id.step)) if (view.shows(id)) {
                    val part = view.findViewById<View>(id)
                    assertTrue("$i $width×$height", part.bottom <= content.height)
                }
                if (view.shows(R.id.verse)) {
                    val verse = view.findViewById<View>(R.id.verse)
                    val french = view.findViewById<TextView>(R.id.french)
                    val top = if (view.shows(R.id.arabic)) view.findViewById<View>(R.id.arabic).top else french.top
                    assertTrue("$i $width×$height", top >= 0 && view.findViewById<View>(R.id.source).bottom <= verse.height && french.layout.height <= french.height)
                }
            }
        }
    }

    @Test fun `a verse is whole or absent`() = everythingFits()

    @Test @Config(fontScale = 1.3f) fun `a verse is whole or absent with large text`() = everythingFits()

    @Test fun `verses are the untouched texts and need no note`() = runBlocking {
        val quran = Quran.load(app)
        for (i in VerseOfDay.places.indices) {
            val v = VerseOfDay.load(app, date.plusDays(i.toLong()))
            assertEquals(v, VerseOfDay.load(app, date.plusDays(i.toLong())))
            val meaning = quran.meanings(v.place.surah)[v.place.verse - 1]
            assertEquals(meaning.text, v.french)
            assertNull(meaning.notes)
            assertFalse(Regex("\\[\\d").containsMatchIn(v.french))
            assertEquals(quran.verses(v.place.surah).list[v.place.verse - 1], v.arabic)
        }
    }

    @Test fun `the step follows what is done, then rests`() = runBlocking {
        val now = at("14:10")
        val before = day(now)
        assertEquals(Act.LEARN_SURAH, before.step!!.act)
        listOf(Act.PRACTICE, Act.LEARN_SURAH, Act.LEARN_LESSON).forEach { app.rafiq.journal.addAct(ActDone(date.toEpochDay(), it)) }
        val after = app.widgetDay(now)
        assertNull(after.step)
        assertEquals("Tout est fait pour aujourd'hui. Qu'Allah l'accepte de vous.", draw(after, 344, 400, now).text(R.id.step_title))
    }

    @Test fun `before the first launch it only invites`() {
        val view = draw(day(at("14:10")).copy(settings = Settings()), 344, 200, at("14:10"))
        assertTrue(view.shows(R.id.message))
        assertFalse(view.shows(R.id.content))
    }

    @Test fun `it wakes at the next change, and only if a widget is placed`() = runBlocking {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val alarms = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
        app.rafiq.settings.update { settings }
        DayWidget.refresh(app, at("14:10"))
        assertEquals(0, alarms.scheduledAlarms.size)
        val widgets = shadowOf(AppWidgetManager.getInstance(app))
        val id = widgets.createWidget(PrayerWidget::class.java, R.layout.widget_small)
        Thread.sleep(1500) // la pose dessine déjà le widget, à l'heure réelle, sur un autre thread
        DayWidget.refresh(app, at("14:10"))
        assertEquals(PrayerCalculator.next(at("14:10"), settings)!!.time.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
        assertEquals("Asr", widgets.getViewFor(id).text(R.id.prayer))
        DayWidget.refresh(app, at("06:00"))
        assertEquals(PrayerCalculator.day(date, settings)!!.sunrise.toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)
    }
}
