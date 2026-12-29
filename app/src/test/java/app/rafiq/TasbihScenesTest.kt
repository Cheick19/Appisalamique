package app.rafiq

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Story
import app.rafiq.data.Tasbih
import app.rafiq.ui.Drop
import app.rafiq.ui.SCENES
import app.rafiq.ui.Stage
import app.rafiq.ui.story
import app.rafiq.ui.misbaha
import app.rafiq.ui.paperGrain
import app.rafiq.ui.scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TasbihScenesTest {
    private fun draw(kind: Int, progress: Float): Bitmap {
        val image = ImageBitmap(540, 1170)
        CanvasDrawScope().draw(Density(1.5f), LayoutDirection.Ltr, Canvas(image), Size(540f, 1170f)) {
            scene(kind, progress, false, paperGrain())
            // Une perle est en train de glisser.
            misbaha(33, progress * 32 + .4f, Offset(size.width / 2, size.height * .56f), size.width * .34f)
        }
        return image.asAndroidBitmap()
    }

    @Test fun `scenes differ and fill up as the count goes on`() {
        val pictures = (0 until SCENES).flatMap { kind -> listOf(0f, .5f, 1f).map { draw(kind, it) } }
        val folder = File("build/screens").apply { mkdirs() }
        pictures.forEachIndexed { i, p -> File(folder, "paysage-${i / 3}-${i % 3}.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        // Aucun paysage n'est identique à un autre.
        assertEquals(pictures.size, pictures.map { p -> IntArray(540) { x -> p.getPixel(x, 700) }.toList() }.toSet().size)
    }

    private fun picture(kind: Story, value: Float, end: Float = 0f, drops: List<Drop> = emptyList(), dark: Boolean = false): Bitmap {
        val image = ImageBitmap(540, 1170)
        CanvasDrawScope().draw(Density(1.5f), LayoutDirection.Ltr, Canvas(image), Size(540f, 1170f)) {
            val grain = paperGrain()
            story(kind, Stage(value, 100, drops, end, 2f, 380f, 1050f, dark, grain))
        }
        return image.asAndroidBitmap()
    }

    private fun pixels(p: Bitmap) = IntArray(540 * 1170).also { p.getPixels(it, 0, 540, 0, 0, 540, 1170) }

    /** Clarté moyenne, de 0 à 255. */
    private fun light(p: Bitmap) = pixels(p).map { ((it shr 16 and 255) + (it shr 8 and 255) + (it and 255)) / 3 }.average()

    @Test fun `each story moves with every touch and ends in light, even in dark mode`() {
        val folder = File("build/screens").apply { mkdirs() }
        Story.entries.forEach { kind ->
            val pictures = listOf(
                "debut" to picture(kind, 0f), "chute" to picture(kind, 12.6f, drops = listOf(Drop(12, .3f))), "choc" to picture(kind, 13f, drops = listOf(Drop(12, .7f))),
                "milieu" to picture(kind, 55.4f, drops = listOf(Drop(54, .85f), Drop(55, .25f))), "presque" to picture(kind, 96f),
                "mi-fin" to picture(kind, 100f, .4f), "fin" to picture(kind, 100f, 1f),
                "nuit" to picture(kind, 55.4f, dark = true), "nuit-100" to picture(kind, 100f, dark = true), "nuit-fin" to picture(kind, 100f, 1f, dark = true),
            )
            pictures.forEach { (name, p) -> File(folder, "scene-$kind-$name.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            // Une scène de nuit peut être la même dans les deux modes.
            val byDay = pictures.filterNot { "nuit" in it.first }
            assertEquals("$kind", byDay.size, byDay.map { (_, p) -> pixels(p).toList() }.toSet().size)
            val by = pictures.toMap()
            assertTrue("$kind", light(by.getValue("nuit-fin")) > light(by.getValue("nuit-100")) + 40)
            assertTrue("$kind", light(by.getValue("nuit-fin")) > .9 * light(by.getValue("fin")))
        }
    }

    @Test fun `every text of the tasbih has one scene`() {
        val tasbih = Tasbih.load(ApplicationProvider.getApplicationContext())
        val all = Story.entries.flatMap { it.texts }
        assertEquals(all.size, all.toSet().size)
        assertEquals(emptySet<String>(), all.toSet() - tasbih.texts.keys)
        val steps = tasbih.groups.flatMap { it.items }.flatMap { it.steps }
        // Adam, Ibrahim, Moussa, Zakariya, Ayyoub, Younous : aucune silhouette sur leurs paroles.
        val prophets = setOf("q_zalamna", "q_taqabbal", "q_salat", "q_parents_pardon", "q_sadri", "q_faqir", "q_zakariya", "q_ayyub", "yunus")
        assertEquals(emptySet<String>(), prophets - tasbih.texts.keys)
        assertEquals(emptySet<String>(), prophets.intersect(Story.BURDEN.texts + Story.CLIMB.texts))
        // Dits une ou trois fois, certains gardent un paysage simple.
        assertEquals(emptyList<String>(), steps.filter { it.count >= 10 && it.story == null }.map { it.text?.id })
    }
}
