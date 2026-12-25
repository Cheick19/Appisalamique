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
import app.rafiq.data.Story
import app.rafiq.ui.Drop
import app.rafiq.ui.SCENES
import app.rafiq.ui.balance
import app.rafiq.ui.burden
import app.rafiq.ui.clearSea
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

    private fun story(kind: Story, value: Float, end: Float = 0f, drops: List<Drop> = emptyList(), dark: Boolean = false): Bitmap {
        val image = ImageBitmap(540, 1170)
        CanvasDrawScope().draw(Density(1.5f), LayoutDirection.Ltr, Canvas(image), Size(540f, 1170f)) {
            val grain = paperGrain()
            when (kind) {
                Story.BURDEN -> burden(value, 100, drops, end, 2f, 380f, 1050f, dark, grain)
                Story.SEA -> clearSea(value, 100, drops, end, 2f, 380f, 1050f, dark, grain)
                Story.BALANCE -> balance(value, 100, drops, end, 2f, 380f, 1050f, dark, grain)
            }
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
                "debut" to story(kind, 0f), "chute" to story(kind, 12.6f, drops = listOf(Drop(12, .3f))), "choc" to story(kind, 13f, drops = listOf(Drop(12, .7f))),
                "milieu" to story(kind, 55.4f, drops = listOf(Drop(54, .85f), Drop(55, .25f))), "presque" to story(kind, 96f),
                "mi-fin" to story(kind, 100f, .4f), "fin" to story(kind, 100f, 1f),
                "nuit" to story(kind, 55.4f, dark = true), "nuit-100" to story(kind, 100f, dark = true), "nuit-fin" to story(kind, 100f, 1f, dark = true),
            )
            pictures.forEach { (name, p) -> File(folder, "scene-$kind-$name.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            assertEquals(pictures.size, pictures.map { (_, p) -> pixels(p).toList() }.toSet().size)
            val by = pictures.toMap()
            assertTrue("$kind", light(by.getValue("nuit-fin")) > light(by.getValue("nuit-100")) + 40)
            assertTrue("$kind", light(by.getValue("nuit-fin")) > .9 * light(by.getValue("fin")))
        }
    }
}
