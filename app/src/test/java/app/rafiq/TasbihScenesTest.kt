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
import app.rafiq.ui.Drop
import app.rafiq.ui.SCENES
import app.rafiq.ui.burden
import app.rafiq.ui.misbaha
import app.rafiq.ui.paperGrain
import app.rafiq.ui.scene
import org.junit.Assert.assertEquals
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

    private fun burdenAt(value: Float, end: Float = 0f, drops: List<Drop> = emptyList(), dark: Boolean = false): Bitmap {
        val image = ImageBitmap(540, 1170)
        CanvasDrawScope().draw(Density(1.5f), LayoutDirection.Ltr, Canvas(image), Size(540f, 1170f)) {
            burden(value, 100, drops, end, 2f, 420f, 1050f, dark, paperGrain())
        }
        return image.asAndroidBitmap()
    }

    @Test fun `the load gets lighter and each touch is seen`() {
        val folder = File("build/screens").apply { mkdirs() }
        val pictures = listOf(
            "debut" to burdenAt(0f), "chute" to burdenAt(12.6f, drops = listOf(Drop(12, .3f))), "choc" to burdenAt(13f, drops = listOf(Drop(12, .7f))),
            "milieu" to burdenAt(55.4f, drops = listOf(Drop(54, .85f), Drop(55, .25f))), "presque" to burdenAt(96f),
            "lache" to burdenAt(100f, .22f), "releve" to burdenAt(100f, .5f), "fin" to burdenAt(100f, 1f), "nuit" to burdenAt(55.4f, dark = true),
        )
        pictures.forEach { (name, p) -> File(folder, "charge-$name.png").outputStream().use { p.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        assertEquals(pictures.size, pictures.map { (_, p) -> IntArray(540 * 1170).also { p.getPixels(it, 0, 540, 0, 0, 540, 1170) }.toList() }.toSet().size)
    }
}
