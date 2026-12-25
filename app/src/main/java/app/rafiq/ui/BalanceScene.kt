package app.rafiq.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Les deux paroles légères sur la langue et lourdes dans la balance : de petites perles de lumière font pencher le plateau.
 * Une balance de marché, dessinée par l'application : elle ne représente pas la Balance du Jour dernier.
 */
fun DrawScope.balance(value: Float, size: Int, drops: List<Drop>, end: Float, time: Float, top: Float, bottom: Float, dark: Boolean, grain: Brush) {
    val progress = (value / size).coerceIn(0f, 1f)
    fun mix(from: Long, to: Long) = lerp(Color(from), Color(to), pass(progress, 0f, 1f))
    val height = bottom - top
    val l = minOf(height * .6f, w * .62f)
    val ground = top + height * .93f
    val line = ground / h
    val rise = pass(end, .05f, .9f)
    val sun = Offset(w * .5f, ground - height * (.08f + .3f * rise))

    drawRect(Brush.verticalGradient(listOf(mix(0xFF101A44, 0xFF6E9FCB), mix(0xFF36407A, 0xFFF0C9A0), mix(0xFF6A5F92, 0xFFFFDC9B)), endY = ground))
    dots(31, 60, 0f, .02f, 1f, line * .8f, w * .0045f, listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF)), 1 - .85f * progress)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9B0), Color(0x00FFE9B0)), sun, w * .7f), w * .7f, sun, alpha = .1f + .6f * progress)
    nightVeil(dark, progress * .5f, end)
    drawRect(grain)
    sunburst(sun, rise, time)
    val veil = if (dark) .45f * (1 - .9f * rise) else 0f
    fun land(from: Long, to: Long) = lerp(mix(from, to), Color(0xFF0A1030), veil)
    hill(line - .1f, line - .04f, line - .08f, land(0xFF3B3F72, 0xFFC79A78), 1f)
    hill(line - .02f, line - .05f, line - .03f, land(0xFF2F3462, 0xFF9C8A5C), 1f)
    hill(line, line - .012f, line, land(0xFF272B52, 0xFF7E7A4C), 1f)

    val brass = Color(0xFFD9A441); val bright = Color(0xFFFFE3A1); val deep = Color(0xFF8A5E22)
    val half = w * .25f
    // Le bras passe toujours sous le compteur, posé en haut à droite.
    val pivot = Offset(w * .5f, top + maxOf(height * .36f, 106.dp.toPx() + half * .24f))
    // Penche à droite au début, à gauche à la fin, avec une petite secousse à chaque perle.
    val angle = (lerp(12f, -12f, pass(progress, 0f, 1f)) - drops.hit() * 1.6f + sin(time * 1.1f) * .5f) * PI.toFloat() / 180
    val arm = Offset(cos(angle) * half, sin(angle) * half)
    val leftEnd = pivot - arm; val rightEnd = pivot + arm
    // Pied
    drawOval(Color.Black, Offset(w * .5f - l * .3f, ground - l * .02f), Size(l * .6f, l * .07f), alpha = .22f)
    drawRoundRect(Brush.verticalGradient(listOf(brass, deep), ground - l * .07f, ground + l * .02f), Offset(w * .5f - l * .23f, ground - l * .06f), Size(l * .46f, l * .07f), CornerRadius(l * .03f))
    drawRoundRect(Brush.verticalGradient(listOf(bright, brass), ground - l * .12f, ground - l * .05f), Offset(w * .5f - l * .12f, ground - l * .11f), Size(l * .24f, l * .06f), CornerRadius(l * .03f))
    drawLine(Brush.horizontalGradient(listOf(bright, brass, deep), w * .5f - l * .025f, w * .5f + l * .025f), Offset(w * .5f, ground - l * .08f), pivot, l * .045f, StrokeCap.Round)
    drawCircle(brass, l * .034f, Offset(w * .5f, lerp(pivot.y, ground, .5f)))

    val pan = l * .235f; val hang = minOf(height * .33f, (ground - pivot.y - half * .21f - pan * .5f) * .86f)
    fun plate(from: Offset, content: (Offset) -> Unit) {
        val c = Offset(from.x, from.y + hang)
        for (dx in listOf(-1f, 1f)) drawLine(deep, from, Offset(c.x + dx * pan * .96f, c.y), l * .01f, StrokeCap.Round)
        content(c)
        drawPath(Path().apply { moveTo(c.x - pan, c.y); cubicTo(c.x - pan * .75f, c.y + pan * .55f, c.x + pan * .75f, c.y + pan * .55f, c.x + pan, c.y); close() }, Brush.horizontalGradient(listOf(bright, brass, deep), c.x - pan, c.x + pan))
        drawLine(bright, Offset(c.x - pan, c.y), Offset(c.x + pan, c.y), l * .018f, StrokeCap.Round)
        drawCircle(brass, l * .02f, from)
    }
    plate(rightEnd) { c ->
        // Des poids de fer
        for ((dx, k) in listOf(-.5f to .3f, .46f to .38f, -.02f to .52f)) {
            val wide = pan * k * .8f; val high = pan * k * 1.25f; val x = c.x + dx * pan
            val iron = Brush.horizontalGradient(listOf(Color(0xFF8E8B9C), Color(0xFF5B586B), Color(0xFF3B394A)), x - wide / 2, x + wide / 2)
            drawRoundRect(iron, Offset(x - wide / 2, c.y - high), Size(wide, high), CornerRadius(wide * .16f))
            drawRoundRect(iron, Offset(x - wide * .13f, c.y - high * 1.16f), Size(wide * .26f, high * .2f), CornerRadius(wide * .05f))
            drawOval(iron, Offset(x - wide * .27f, c.y - high * 1.32f), Size(wide * .54f, high * .2f))
        }
    }
    plate(leftEnd) { c ->
        val light = pass(progress, 0f, 1f)
        val halo = pan * (.5f + 1.7f * light + .5f * rise)
        val heart = c - Offset(0f, pan * .25f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0B8), Color(0x00FFE9A8)), heart, halo), halo, heart, alpha = (.15f + .8f * light).coerceAtMost(1f))
        // Les perles s'entassent : une dizaine suffit à remplir le plateau.
        val r = pan * .17f
        val places = listOf(0f to 0, -1f to 0, 1f to 0, -2f to 0, 2f to 0, -.5f to 1, .5f to 1, -1.5f to 1, 1.5f to 1, 0f to 2, -1f to 2, 1f to 2, -.5f to 3, .5f to 3)
        places.forEachIndexed { i, (dx, row) ->
            val own = pass(progress * places.size, i.toFloat(), i + 1f)
            if (own > 0) {
                val at = Offset(c.x + dx * r * 2, c.y - r * (.8f + row * 1.72f))
                drawCircle(Color(0xFFFFE08A), r * 1.7f * own, at, alpha = .35f)
                drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFFFE7A6), Color(0xFFF2B95A)), at - Offset(r * .3f, r * .35f), r * 1.5f), r * own, at)
            }
        }
    }
    drawLine(deep, leftEnd, rightEnd, l * .048f, StrokeCap.Round)
    drawLine(brass, leftEnd, rightEnd, l * .034f, StrokeCap.Round)
    drawLine(bright, leftEnd - Offset(0f, l * .008f), rightEnd - Offset(0f, l * .008f), l * .008f, StrokeCap.Round)
    drawCircle(deep, l * .05f, pivot); drawCircle(bright, l * .034f, pivot)
    drawPath(Path().apply { moveTo(pivot.x - l * .022f, pivot.y - l * .04f); lineTo(pivot.x + sin(angle) * l * .16f, pivot.y - cos(angle) * l * .16f); lineTo(pivot.x + l * .022f, pivot.y - l * .04f); close() }, brass)

    lights(pass(end, .3f, 1f), time, Offset(w * .5f, ground), height)
    beadString(value, size, drops, top, Offset(leftEnd.x, leftEnd.y + hang - pan * (.2f + .7f * progress)), l, w * .3f)
}
