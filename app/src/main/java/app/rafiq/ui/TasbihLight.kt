package app.rafiq.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/* Ce que partagent les scènes animées du tasbih : le fil, la perle qui tombe et la lumière. */

/** Une perle partie du fil. [t] de 0 à 1 : elle tombe jusqu'à [LANDING], puis se change en lumière. */
data class Drop(val id: Int, val t: Float) {
    /** Depuis l'arrivée, de 0 à 1. Négatif pendant la chute. */
    val landed get() = (t - LANDING) / (1 - LANDING)
}

internal const val LANDING = .5f

/** Passage doux de 0 à 1 quand [x] va de [from] à [to]. */
internal fun pass(x: Float, from: Float, to: Float): Float { val t = ((x - from) / (to - from)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

/** Élan donné par les perles qui touchent, de 0 à 1. */
internal fun List<Drop>.hit() = maxOfOrNull { if (it.landed < 0) 0f else sin(it.landed.coerceAtMost(1f) * PI.toFloat()) } ?: 0f

/** Voile du mode sombre. Il se lève à la fin : la lumière arrive aussi la nuit. */
internal fun DrawScope.nightVeil(dark: Boolean, progress: Float, end: Float) {
    if (dark) drawRect(Color(0xFF0A1030), alpha = (.5f - .14f * progress) * (1 - .94f * pass(end, .1f, .8f)))
}

/** Le grand soleil de la fin : un halo large et des rayons qui tournent lentement. */
internal fun DrawScope.sunburst(center: Offset, shown: Float, time: Float, reach: Float = h * .75f) {
    if (shown <= 0) return
    val warm = Color(0xFFFFE28A); val clear = Color(0x00FFE9A8)
    drawCircle(Brush.radialGradient(0f to warm.copy(alpha = .95f), .35f to Color(0x99FFEDB0), 1f to clear, center = center, radius = reach), reach, center, alpha = shown)
    repeat(16) { i ->
        val a = 2 * PI.toFloat() * i / 16 + time * .05f
        val wide = if (i % 2 == 0) .075f else .04f
        val far = reach * (if (i % 2 == 0) 1f else .8f) * (.55f + .45f * shown)
        drawPath(Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + cos(a - wide) * far, center.y + sin(a - wide) * far)
            lineTo(center.x + cos(a + wide) * far, center.y + sin(a + wide) * far); close()
        }, Brush.radialGradient(listOf(Color(0xDDFFFBE6), Color(0x00FFFBE6)), center, far), alpha = .75f * shown)
    }
    drawCircle(Brush.radialGradient(0f to Color.White, .45f to Color(0xF2FFFDF0), 1f to Color(0x00FFFDF0), center = center, radius = w * .3f), w * .3f, center, alpha = shown)
}

/** Lueurs qui montent à la fin. */
internal fun DrawScope.lights(shown: Float, time: Float, from: Offset, height: Float) {
    if (shown <= 0) return
    val random = Random(21)
    repeat(34) { i ->
        val x = from.x + (random.nextFloat() - .5f) * w * .95f
        val speed = .05f + random.nextFloat() * .06f
        val rise = (random.nextFloat() + shown * .5f + time * speed) % 1f
        val fade = sin(rise * PI.toFloat()) * shown
        val at = Offset(x + sin(time + i) * w * .01f, from.y - height * rise)
        val r = w * (.005f + .007f * random.nextFloat())
        drawCircle(Color(0xFFFFD866), r * 2.8f, at, alpha = .22f * fade)
        drawCircle(Color.White, r, at, alpha = fade)
    }
}

/** Le chapelet tendu en haut, jusqu'à [tip]. La dernière perle se détache et tombe vers [target]. [l] règle la taille. */
internal fun DrawScope.beadString(value: Float, size: Int, drops: List<Drop>, top: Float, target: Offset, l: Float, tip: Float) {
    val r = l * .042f
    val left = size - value
    fun y(x: Float): Float { val u = 1 - x / tip; return top + l * .13f - l * .1f * u * u }
    fun x(i: Float) = tip - i * r * 2.08f
    // Il reste [left] perles avant le pompon ; elles avancent pendant que la dernière tombe.
    val slide = left - floor(left)
    val shown = floor(left).toInt()
    val head = x(left)
    drawPath(Path().apply { moveTo(-r, y(-r)); for (k in 0..12) { val at = -r + (tip + r) * k / 12; lineTo(at, y(at)) } }, Color(0xFF6B4A2E), style = Stroke(r * .2f))
    fun bead(c: Offset, light: Float = 0f) {
        drawCircle(Color.Black, r * 1.02f, c + Offset(r * .14f, r * .26f), alpha = .18f)
        drawCircle(Brush.radialGradient(0f to lerp(Color(0xFFFBD9A0), Color.White, light), .5f to lerp(Color(0xFFCB8742), Color(0xFFFFE3A1), light), 1f to lerp(Color(0xFF7A431C), Color(0xFFF2B95A), light), center = c - Offset(r * .35f, r * .4f), radius = r * 1.6f), r, c)
        drawCircle(Color.White, r * .18f, c - Offset(r * .36f, r * .42f), alpha = .7f)
    }
    var i = 0
    while (i < shown && x(i + slide) > -r) { val at = x(i + slide); bead(Offset(at, y(at))); i++ }
    if (head > -r * 4) {
        val c = Offset(head, y(head))
        for (k in -2..2) drawLine(Color(0xFF1F6B57), c + Offset(k * r * .15f, r * 1.2f), c + Offset(k * r * .4f, r * 3.6f), r * .28f, StrokeCap.Round)
        drawOval(Brush.verticalGradient(listOf(Color(0xFFFFF3D6), Color(0xFFD9B77E)), c.y - r * 1.4f, c.y + r * 1.4f), c - Offset(r * .85f, r * 1.4f), Size(r * 1.7f, r * 2.8f))
    }
    val start = Offset(tip, y(tip))
    drops.forEach { d ->
        val t = d.t / LANDING
        fun at(t: Float) = Offset(lerp(start.x, target.x, t), lerp(start.y, target.y, t * t))
        if (t < 1) {
            // Traînée de lumière.
            for (k in 5 downTo 1) drawCircle(Color(0xFFFFE3A1), r * (1 - k * .12f), at((t - k * .05f).coerceAtLeast(0f)), alpha = .14f)
            bead(at(t), t)
        } else {
            val s = d.landed.coerceIn(0f, 1f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3CF), Color(0x00FFF3CF)), target, r * (2.5f + 6 * s)), r * (2.5f + 6 * s), target, alpha = 1 - s)
            val random = Random(d.id)
            repeat(8) { k ->
                val a = PI.toFloat() * (1.08f + .84f * (k + random.nextFloat() * .6f) / 8)
                val far = l * (.1f + .12f * random.nextFloat()) * (1 - (1 - s) * (1 - s))
                drawCircle(Color(0xFFFFEDB8), r * .32f * (1 - s * .6f), target + Offset(cos(a) * far, sin(a) * far + l * .1f * s * s), alpha = 1 - s)
            }
        }
    }
}
