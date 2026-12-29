package app.rafiq.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Gloire et louange : l'écume se retire et la mer devient claire, d'après « même si elles étaient comme l'écume de la mer ».
 * Une barque vide avance d'un peu à chaque zikr, vers la lumière.
 */
fun DrawScope.clearSea(value: Float, size: Int, drops: List<Drop>, end: Float, time: Float, top: Float, bottom: Float, dark: Boolean, grain: Brush) {
    val progress = (value / size).coerceIn(0f, 1f)
    fun mix(from: Long, to: Long) = lerp(Color(from), Color(to), pass(progress, 0f, 1f))
    val height = bottom - top
    val l = minOf(height * .6f, w * .62f)
    val horizon = top + height * .5f
    val rise = pass(end, .05f, .9f)
    val sun = Offset(w * .6f, horizon - w * (.02f + .06f * progress + .1f * rise))

    drawRect(Brush.verticalGradient(listOf(mix(0xFF47546B, 0xFF7FBDE0), mix(0xFF7C889A, 0xFFCFE4E2), mix(0xFFA3A3A8, 0xFFFFE0A6)), endY = horizon))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3CF), Color(0x00FFF3CF)), sun, w * .6f), w * .6f, sun, alpha = .2f + .6f * progress)
    for ((i, c) in listOf(Triple(.15f, .12f, .15f), Triple(.55f, .2f, .13f), Triple(.9f, .3f, .14f), Triple(.3f, .32f, .1f)).withIndex()) {
        val (x, y, r) = c
        val away = (if (i % 2 == 0) -1 else 1) * progress * .3f
        cloud(w * (x + away + .012f * sin(time * .3f + i * 1.9f)), top + height * y, w * r * .7f, mix(0xFF667086, 0xFFFFFFFF), 1 - .75f * pass(progress, .1f + i * .12f, .6f + i * .12f))
    }
    val sea = Size(w, h - horizon)
    drawRect(Brush.verticalGradient(listOf(mix(0xFF6E7F8E, 0xFF8FD3D0), mix(0xFF4B6073, 0xFF3BA3B5), mix(0xFF2F4154, 0xFF1E7893)), startY = horizon, endY = h), Offset(0f, horizon), sea)
    nightVeil(dark, progress, end)
    drawRect(grain)
    // Le ciel seul reçoit les rayons ; la mer en garde le reflet.
    sunburst(sun, rise, time)
    drawRect(Brush.verticalGradient(listOf(lerp(mix(0xFF6E7F8E, 0xFF8FD3D0), Color(0xFFFFF0BE), rise * .7f), mix(0xFF4B6073, 0xFF3BA3B5), mix(0xFF2F4154, 0xFF1E7893)), startY = horizon, endY = h), Offset(0f, horizon), sea, alpha = .72f * rise)

    fun depth(k: Float) = horizon + (h - horizon) * k
    // Chemin de lumière sur l'eau.
    for (i in 0 until 22) {
        val k = .015f + i * i * .0021f
        val half = w * (.03f + .2f * k) * (.55f + .45f * sin(i * 2.3f + time * 1.4f)) * (1 + .7f * rise)
        val x = sun.x - (sun.x - w * .5f) * k + sin(time * .9f + i) * w * .012f
        drawLine(Color(0xFFFFF4C9), Offset(x - half, depth(k)), Offset(x + half, depth(k)), w * (.004f + .012f * k), StrokeCap.Round, alpha = (.1f + .45f * progress + .45f * rise).coerceAtMost(1f))
    }
    // Vagues
    for (row in 1..9) {
        val k = row * row / 90f
        val y = depth(k); val wave = w * (.12f + .22f * k)
        val move = (time * (.02f + .04f * k) * w + value * w * .012f) % (2 * wave)
        drawPath(Path().apply {
            var x = -2 * wave - move
            moveTo(x, y)
            while (x < w + wave) { quadraticTo(x + wave / 2, y - w * .02f * (.3f + k) * (1.5f - .9f * progress), x + wave, y); quadraticTo(x + wave * 1.5f, y + w * .008f * (.3f + k), x + 2 * wave, y); x += 2 * wave }
        }, Color.White, alpha = .28f, style = Stroke(w * (.003f + .005f * k), cap = StrokeCap.Round))
    }
    val target = Offset(w * .4f, depth(.42f))
    // Écume : elle s'efface d'abord là où tombent les perles, puis de plus en plus loin.
    val random = Random(17)
    repeat(120) { i ->
        val k = .02f + random.nextFloat().let { it * it } * .95f
        val x = w * (random.nextFloat() * 1.1f - .05f); val y = depth(k)
        val r = w * (.012f + .05f * k) * (.6f + .7f * random.nextFloat())
        val far = (hypot((x - target.x) / w, (y - target.y) / (h - horizon)) / .85f).coerceAtMost(1f)
        val shown = 1 - pass(progress, far * .82f - .06f, far * .82f + .18f)
        if (shown <= 0) return@repeat
        val at = Offset(x + sin(time * .7f + i) * r * .3f, y + sin(time * 1.1f + i * 2) * r * .12f)
        for ((dx, dy, q) in listOf(Triple(-1.1f, .1f, .55f), Triple(-.35f, -.12f, .8f), Triple(.5f, 0f, .65f), Triple(1.2f, .14f, .42f)))
            drawOval(Color(0xFFF4F7F8), Offset(at.x + dx * r - r * q, at.y + dy * r - r * q * .5f), Size(2 * r * q, r * q), alpha = .8f * shown * (if (dark) .6f + .4f * end else 1f))
    }
    // Ronds dans l'eau
    drops.forEach { d ->
        if (d.landed >= 0) for (ring in 0..2) {
            val s = (d.landed * 1.3f - ring * .18f).coerceIn(0f, 1f)
            if (s > 0) drawOval(Color(0xFFFFF6D5), Offset(target.x - l * .38f * s, target.y - l * .11f * s), Size(l * .76f * s, l * .22f * s), style = Stroke(l * .014f), alpha = (1 - s) * .9f)
        }
    }
    boat(Offset(w * lerp(.25f, .6f, pass(progress, 0f, 1f)), depth(lerp(.17f, .075f, progress)) + sin(time * 1.2f) * l * .008f), l * lerp(.58f, .4f, progress), pass(progress, 0f, .8f), sin(time * 1.1f) * 2.2f * (1.4f - progress))
    lights(pass(end, .3f, 1f), time, Offset(w * .5f, h * .93f), height)
    beadString(value, size, drops, top, target, l, w * .47f)
}

/** Une barque vide. Sa voile se gonfle avec [wind]. */
internal fun DrawScope.boat(at: Offset, s: Float, wind: Float, tilt: Float) = rotate(tilt, at) {
    val wood = Color(0xFF6B4129)
    drawOval(Color(0xFF16394A), Offset(at.x - s * .46f, at.y + s * .02f), Size(s * .95f, s * .1f), alpha = .3f)
    drawLine(wood, Offset(at.x - s * .04f, at.y), Offset(at.x - s * .04f, at.y - s * .92f), s * .032f, StrokeCap.Round)
    drawPath(Path().apply {
        moveTo(at.x - s * .01f, at.y - s * .9f)
        quadraticTo(at.x + s * (.12f + .5f * wind), at.y - s * .5f, at.x + s * (.1f + .3f * wind), at.y - s * .14f)
        lineTo(at.x - s * .01f, at.y - s * .16f); close()
    }, Brush.horizontalGradient(listOf(Color(0xFFE9D3A8), Color(0xFFFFF8E4)), at.x, at.x + s * .5f))
    drawPath(Path().apply { moveTo(at.x - s * .08f, at.y - s * .82f); lineTo(at.x - s * (.12f + .2f * wind), at.y - s * .15f); lineTo(at.x - s * .08f, at.y - s * .15f); close() }, Color(0xFFD98C54))
    drawPath(Path().apply {
        moveTo(at.x - s * .5f, at.y - s * .12f); quadraticTo(at.x - s * .3f, at.y + s * .13f, at.x, at.y + s * .1f)
        quadraticTo(at.x + s * .36f, at.y + s * .1f, at.x + s * .54f, at.y - s * .16f); quadraticTo(at.x, at.y + s * .02f, at.x - s * .5f, at.y - s * .12f); close()
    }, wood)
    drawPath(Path().apply { moveTo(at.x - s * .5f, at.y - s * .12f); quadraticTo(at.x, at.y + s * .02f, at.x + s * .54f, at.y - s * .16f) }, Color(0xFFE2B453), style = Stroke(s * .025f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
