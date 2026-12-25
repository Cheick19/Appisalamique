package app.rafiq

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.rafiq.data.ActDone
import app.rafiq.data.FastLog
import app.rafiq.data.FastStatus
import app.rafiq.data.Learned
import app.rafiq.data.PrayerLog
import app.rafiq.data.PrayerStatus
import app.rafiq.data.Progress
import app.rafiq.data.gardens
import app.rafiq.data.totals
import app.rafiq.domain.Act
import app.rafiq.domain.Garden
import app.rafiq.domain.Grove
import app.rafiq.domain.Prayer
import app.rafiq.ui.GARDEN_RATIO
import app.rafiq.ui.GardenSky
import app.rafiq.ui.PLACES
import app.rafiq.ui.garden
import app.rafiq.ui.paperGrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GardenTest {
    @Test fun `each kind of act grows its own part`() {
        val garden = gardens(
            listOf(PrayerLog(1, Prayer.FAJR, PrayerStatus.LATE), PrayerLog(1, Prayer.ASR, PrayerStatus.MISSED), PrayerLog(1, Prayer.ISHA, PrayerStatus.EXCUSED), PrayerLog(0, Prayer.ISHA, PrayerStatus.MADE_UP)),
            listOf(ActDone(1, Act.QURAN), ActDone(1, Act.SLEEP), ActDone(1, Act.PRACTICE), ActDone(1, Act.LEARN_LESSON), ActDone(1, Act.WITR)),
            listOf(Learned(1, Progress.VERSES, "112", 4), Learned(1, Progress.LESSON, "a", 1), Learned(1, Progress.ZIKR, "b", 1)),
            listOf(FastLog(1, FastStatus.FASTED), FastLog(0, FastStatus.TO_MAKE_UP)),
        ).single()
        assertEquals(mapOf(Grove.TREES to 3, Grove.FLOWERS to 2, Grove.RIVER to 5, Grove.LIGHTS to 1, Grove.WORKS to 1, Grove.PALMS to 1), garden.counts)
    }

    @Test fun `a missed prayer or a long absence never takes anything away`() {
        val prayed = (1L..10).map { PrayerLog(it, Prayer.FAJR, PrayerStatus.ON_TIME) }
        val missed = (11L..400).map { PrayerLog(it, Prayer.FAJR, PrayerStatus.MISSED) }
        assertEquals(gardens(prayed, emptyList(), emptyList(), emptyList()), gardens(prayed + missed, emptyList(), emptyList(), emptyList()))
    }

    @Test fun `a full garden stays and a new one opens the next day`() {
        val days = (1L..100).associateWith { mapOf(Grove.TREES to 5, Grove.FLOWERS to 1) }
        val all = Garden.all(days)
        assertEquals(listOf(200, 200, 100), all.map { it.counts[Grove.TREES] })
        assertEquals(mapOf(Grove.TREES to 500, Grove.FLOWERS to 100), all.totals().filterValues { it > 0 })
        assertEquals(all.take(2), Garden.all(days.filterKeys { it <= 80 }))
        assertTrue(Garden.all(emptyMap()).single().isEmpty)
    }

    @Test fun `every single act can be seen`() = Grove.entries.forEach { g ->
        val steps = (0..g.full).map { Garden(mapOf(g to it)).grown(g) }
        assertTrue(steps.zipWithNext().all { (a, b) -> b > a })
        assertEquals(1f, steps.last())
        assertTrue(steps[1] > .03f)
    }

    private fun draw(place: Int, grown: Float, sky: GardenSky, festive: Boolean = false, only: Grove? = null): Bitmap {
        val image = ImageBitmap(612, 600)
        CanvasDrawScope().draw(Density(1.5f), LayoutDirection.Ltr, Canvas(image), Size(600 * GARDEN_RATIO, 600f)) {
            garden(place, { if (only == null || only == it) grown else 0f }, sky, festive, paperGrain())
        }
        return image.asAndroidBitmap()
    }

    @Test fun `gardens differ and every part shows from the first act`() {
        val folder = File("build/screens").apply { mkdirs() }
        fun save(name: String, b: Bitmap) = File(folder, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        for (p in 0 until PLACES) listOf(0f, .12f, .5f, 1f).forEachIndexed { i, g -> save("jardin-$p-$i", draw(p, g, GardenSky.DAY)) }
        GardenSky.entries.forEach { save("jardin-ciel-${it.name}", draw(it.ordinal, .8f, it, festive = it == GardenSky.NIGHT)) }
        val bare = draw(0, 0f, GardenSky.DAY)
        Grove.entries.forEach { g -> assertTrue(g.name, !draw(0, Garden.grown(g, 1f), GardenSky.DAY, only = g).sameAs(bare)) }
    }
}
