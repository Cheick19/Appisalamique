package app.rafiq.ui

import androidx.compose.ui.geometry.CornerRadius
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
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/*
 * Demander pardon : une silhouette sans visage marche sous un sac, qui s'allège à mesure que l'on compte.
 * Une image pour encourager : rien n'est écrit sur le sac et aucun péché n'est compté, car nul ne sait ce qui est pardonné.
 */

/** Une perle partie du fil. [t] de 0 à 1 : elle tombe jusqu'à [LANDING], puis touche le sac. */
data class Drop(val id: Int, val t: Float)

private const val LANDING = .5f

private fun pass(x: Float, from: Float, to: Float): Float { val t = ((x - from) / (to - from)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

private operator fun Offset.plus(o: Pair<Float, Float>) = Offset(x + o.first, y + o.second)

/** Ciel lourd au début, clair à la fin. [ground] : hauteur du sol. [time] en secondes, pour les nuages. */
private fun DrawScope.clearingSky(progress: Float, end: Float, time: Float, top: Float, ground: Float) {
    fun mix(from: Long, to: Long) = lerp(Color(from), Color(to), pass(progress, 0f, 1f))
    drawRect(Brush.verticalGradient(listOf(mix(0xFF4B5672, 0xFF8CC0DE), mix(0xFF7E8299, 0xFFF3E2BF), mix(0xFFA49C9F, 0xFFFBD9A0)), endY = ground))
    // La lumière est devant lui, au bout du chemin.
    val sun = Offset(w * (.88f - .06f * end), ground - w * (.1f + .12f * progress + .22f * pass(end, .2f, 1f)))
    val glow = w * (.5f + .5f * progress + .5f * end)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3CF), Color(0x00FFF3CF)), sun, glow), glow, sun, alpha = .25f + .6f * progress)
    if (end > 0) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFF4), Color(0x00FFF9DC)), sun, w * .42f), w * .42f, sun, alpha = pass(end, .2f, 1f))
    drawCircle(Color(0xFFFFFBEB), w * .07f, sun, alpha = .2f + .8f * progress)
    val height = ground - top
    // Les nuages s'écartent et pâlissent.
    for ((i, c) in listOf(Triple(.12f, .16f, .15f), Triple(.45f, .06f, .18f), Triple(.8f, .2f, .16f), Triple(.62f, .36f, .12f), Triple(.22f, .4f, .11f)).withIndex()) {
        val (x, y, r) = c
        val away = (if (i % 2 == 0) -1 else 1) * progress * .35f
        val shown = 1 - pass(progress, .15f + i * .12f, .5f + i * .12f)
        cloud(w * (x + away + .012f * sin(time * .35f + i * 1.7f)), top + height * y, w * r * .8f, mix(0xFF5C6480, 0xFFFFFFFF), shown)
    }
    val line = ground / h
    hill(line - .09f, line - .05f, line - .11f, mix(0xFF73708A, 0xFFB9B98A), 1f)
    hill(line - .03f, line - .06f, line - .025f, mix(0xFF686680, 0xFF9DAF78), 1f)
}

/** Le chemin défile d'un pas par zikr. */
private fun DrawScope.path(progress: Float, steps: Float, stride: Float, ground: Float) {
    fun mix(from: Long, to: Long) = lerp(Color(from), Color(to), pass(progress, 0f, 1f))
    drawRect(Brush.verticalGradient(listOf(mix(0xFF6C6478, 0xFFD9B27C), mix(0xFF4F495F, 0xFFB98A55)), startY = ground, endY = h), Offset(0f, ground - 1), Size(w, h - ground + 1))
    val random = Random(4)
    repeat(26) { i ->
        val depth = random.nextFloat()
        val far = random.nextFloat() * w * 1.2f - steps * stride * (1 + depth * .8f)
        val x = far - floor(far / (w * 1.2f)) * w * 1.2f - w * .1f
        val y = ground + (h - ground) * (.05f + depth * .8f)
        // De petites pousses vertes apparaissent sur la fin.
        val green = pass(progress, .35f + i * .02f, .5f + i * .02f)
        if (i % 3 == 0 && green > 0) for (a in -1..1) drawLine(Color(0xFF6E9A54), Offset(x, y), Offset(x + a * w * .012f, y - w * (.03f - .006f * a * a) * green), w * .007f, StrokeCap.Round)
        else drawOval(mix(0xFF433E52, 0xFFA2744A), Offset(x, y), Size(w * (.012f + depth * .016f), w * .008f), alpha = .6f)
    }
}

/**
 * [value] : zikr dits, sur [size] (entre deux entiers pendant le mouvement). [end] de 0 à 1 : la fin, une fois le nombre atteint.
 * [top] : bas du papier où le texte est écrit.
 */
fun DrawScope.burden(value: Float, size: Int, drops: List<Drop>, end: Float, time: Float, top: Float, bottom: Float, dark: Boolean, grain: Brush) {
    val progress = (value / size).coerceIn(0f, 1f)
    val height = bottom - top
    val ground = top + height * .94f
    val l = minOf(height * .6f, w * .62f)
    clearingSky(progress, end, time, top, ground)
    lights(pass(end, .3f, 1f), time, Offset(w * .5f, ground), height)
    path(progress, value, l * .3f, ground)
    if (dark) drawRect(Color(0xFF0A1030), alpha = .5f - .12f * end)
    drawRect(grain)

    val up = pass(end, .12f, .55f)
    val dua = pass(end, .5f, .95f)
    // Un coup sur le sac le fait fléchir un instant.
    val hit = drops.maxOfOrNull { if (it.t < LANDING) 0f else sin(((it.t - LANDING) / (1 - LANDING)).coerceIn(0f, 1f) * PI.toFloat()) } ?: 0f
    val bend = lerp(lerp(1.02f, .5f, progress), .03f, up)
    val body = Color(0xFF26304F)
    val behind = Color(0xFF3C4870)

    fun dir(angle: Float, length: Float) = sin(angle) * length to -cos(angle) * length
    // Jambes : un pas par zikr. Les genoux plient davantage sous la charge.
    val phase = value * PI.toFloat()
    val swing = .42f * (1 - up)
    fun leg(p: Float): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val thigh = PI.toFloat() + sin(p) * swing - bend * .32f
        val shin = thigh + bend * .5f + maxOf(0f, cos(p)) * .75f * (1 - up)
        val knee = dir(thigh, l * .24f); val foot = dir(shin, l * .24f)
        return knee to (knee.first + foot.first to knee.second + foot.second)
    }
    val legs = listOf(leg(phase + PI.toFloat()), leg(phase))
    val x = w * .43f
    val hip = Offset(x, ground - legs.maxOf { it.second.second } - l * .03f + hit * l * .012f)
    val shoulder = hip + dir(bend, l * .33f)
    val head = shoulder + dir(bend * .82f + .1f, l * .15f)

    fun limb(color: Color, thick: Float, points: List<Offset>) = drawPath(
        Path().apply { moveTo(points[0].x, points[0].y); points.drop(1).forEach { lineTo(it.x, it.y) } }, color,
        style = Stroke(l * thick, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawOval(Color.Black, Offset(x - l * .22f, ground - l * .015f), Size(l * .44f, l * .045f), alpha = .2f)

    // Sac : porté, puis glissé à terre et laissé derrière.
    val fall = pass(end, 0f, .3f)
    val r = l * .235f * lerp(1f, .42f, progress)
    val carried = hip + dir(bend, l * .24f) + (-cos(bend) * (r * .82f + l * .03f) to -sin(bend) * (r * .82f + l * .03f))
    val ending = Offset(x - l * .42f, ground - r * .5f)
    val sack = Offset(lerp(carried.x, ending.x, fall), lerp(carried.y, ending.y, fall * fall))

    fun arm(color: Color, shift: Float) {
        // Main sur la corde du sac, puis mains ouvertes devant soi.
        val strapElbow = shoulder + (l * .1f + shift to l * .14f)
        val strapHand = shoulder + (l * .1f * cos(bend) + shift to -l * .02f + l * .1f * sin(bend))
        val duaElbow = shoulder + (l * .05f + shift to l * .16f)
        val duaHand = shoulder + (l * .18f + shift to l * .035f)
        fun mix(a: Offset, b: Offset) = Offset(lerp(a.x, b.x, dua), lerp(a.y, b.y, dua))
        limb(color, .055f, listOf(shoulder, mix(strapElbow, duaElbow), mix(strapHand, duaHand)))
    }
    fun legLine(color: Color, i: Int) = limb(color, .075f, listOf(hip, hip + legs[i].first, hip + legs[i].second, hip + legs[i].second + (l * .055f to 0f)))

    legLine(behind, 0)
    arm(behind, l * .035f)
    if (fall < 1f) drawLine(Color(0xFF8C6A42), sack + (r * .35f to -r * .8f), shoulder + (l * .06f to l * .02f), l * .016f, StrokeCap.Round, alpha = 1 - fall)
    legLine(body, 1)
    limb(body, .125f, listOf(hip, shoulder))
    limb(body, .05f, listOf(shoulder, head))
    drawCircle(body, l * .072f, head)
    burlap(sack, r, hit, lerp(-bend * 32f, 0f, fall), progress)
    arm(body, 0f)

    beadString(value, size, drops, top, sack.copy(y = sack.y - r), l)
}

/** Le sac : une toile nouée, qui se vide. */
private fun DrawScope.burlap(center: Offset, r: Float, hit: Float, tilt: Float, progress: Float) = rotate(tilt, center) {
    val flat = 1 - hit * .1f; val wide = 1 + hit * .08f
    val rx = r * wide; val ry = r * flat
    val base = center.y + r
    val shape = Path().apply {
        moveTo(center.x - rx * .25f, base - 2 * ry * .98f)
        cubicTo(center.x - rx * 1.25f, base - 1.55f * ry, center.x - rx * 1.25f, base, center.x - rx * .5f, base)
        lineTo(center.x + rx * .5f, base)
        cubicTo(center.x + rx * 1.25f, base, center.x + rx * 1.25f, base - 1.55f * ry, center.x + rx * .25f, base - 2 * ry * .98f)
        close()
    }
    drawPath(shape, Brush.radialGradient(listOf(Color(0xFFB98F5E), Color(0xFF7C5735)), center - Offset(r * .3f, r * .4f), r * 1.7f))
    val seam = Color(0xFF5E4027)
    // Bosses des pierres, moins nombreuses quand il se vide.
    val random = Random(9)
    repeat(((1 - progress) * 7).toInt()) {
        val at = Offset(center.x + (random.nextFloat() - .5f) * rx * 1.2f, base - ry * (.3f + random.nextFloat() * .9f))
        drawArc(seam, 200f, 150f, false, at - Offset(r * .2f, r * .16f), Size(r * .4f, r * .34f), style = Stroke(r * .035f, cap = StrokeCap.Round), alpha = .6f)
    }
    for (side in listOf(-1f, 1f)) drawLine(seam, Offset(center.x + side * rx * .12f, base - 1.85f * ry), Offset(center.x + side * rx * .5f, base - 1.1f * ry), r * .035f, StrokeCap.Round, alpha = .6f)
    // Nœud
    val knot = Offset(center.x, base - 1.98f * ry)
    for (side in listOf(-1f, 1f)) drawPath(Path().apply {
        moveTo(knot.x, knot.y); lineTo(knot.x + side * r * .42f, knot.y - r * .34f); lineTo(knot.x + side * r * .1f, knot.y - r * .4f); close()
    }, Color(0xFFA47A4B))
    drawRoundRect(seam, knot - Offset(r * .3f, r * .08f), Size(r * .6f, r * .17f), CornerRadius(r * .08f))
}

/** Le chapelet tendu en haut : la dernière perle se détache, tombe, et se change en lumière sur le sac. */
private fun DrawScope.beadString(value: Float, size: Int, drops: List<Drop>, top: Float, target: Offset, l: Float) {
    val r = l * .042f
    val tip = w * .47f
    val left = size - value
    fun y(x: Float): Float { val u = 1 - x / tip; return top + l * .13f - l * .1f * u * u }
    fun x(i: Float) = tip - i * r * 2.08f
    // Il reste [left] perles avant le pompon ; elles avancent pendant que la dernière tombe.
    val slide = left - floor(left)
    val shown = floor(left).toInt()
    val head = x(left)
    val from = maxOf(head, -r * 4)
    drawPath(Path().apply { moveTo(-r, y(-r)); for (k in 0..12) { val at = -r + (tip + r) * k / 12; lineTo(at, y(at)) } }, Color(0xFF6B4A2E), style = Stroke(r * .2f))
    fun bead(c: Offset, alpha: Float = 1f, light: Float = 0f) {
        drawCircle(Color.Black, r * 1.02f, c + Offset(r * .14f, r * .26f), alpha = .18f * alpha)
        drawCircle(Brush.radialGradient(0f to lerp(Color(0xFFFBD9A0), Color.White, light), .5f to lerp(Color(0xFFCB8742), Color(0xFFFFE3A1), light), 1f to lerp(Color(0xFF7A431C), Color(0xFFF2B95A), light), center = c - Offset(r * .35f, r * .4f), radius = r * 1.6f), r, c, alpha = alpha)
        drawCircle(Color.White, r * .18f, c - Offset(r * .36f, r * .42f), alpha = .7f * alpha)
    }
    var i = 0
    while (i < shown && x(i + slide) > -r) { val at = x(i + slide); bead(Offset(at, y(at))); i++ }
    if (head > -r * 4) {
        val c = Offset(from, y(from))
        for (k in -2..2) drawLine(Color(0xFF1F6B57), c + Offset(k * r * .15f, r * 1.2f), c + Offset(k * r * .4f, r * 3.6f), r * .28f, StrokeCap.Round)
        drawOval(Brush.verticalGradient(listOf(Color(0xFFFFF3D6), Color(0xFFD9B77E)), c.y - r * 1.4f, c.y + r * 1.4f), c - Offset(r * .85f, r * 1.4f), Size(r * 1.7f, r * 2.8f))
    }
    val start = Offset(tip, y(tip))
    drops.forEach { d ->
        val t = d.t / LANDING
        if (t < 1) {
            val at = Offset(lerp(start.x, target.x, t), lerp(start.y, target.y, t * t))
            // Traînée de lumière.
            for (k in 5 downTo 1) { val b = (t - k * .05f).coerceAtLeast(0f); drawCircle(Color(0xFFFFE3A1), r * (1 - k * .12f), Offset(lerp(start.x, target.x, b), lerp(start.y, target.y, b * b)), alpha = .1f) }
            bead(at, light = t)
        } else {
            val s = ((d.t - LANDING) / (1 - LANDING)).coerceIn(0f, 1f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3CF), Color(0x00FFF3CF)), target, r * (2 + 5 * s)), r * (2 + 5 * s), target, alpha = .9f * (1 - s))
            val random = Random(d.id)
            repeat(7) { k ->
                val a = PI.toFloat() * (1.08f + .84f * (k + random.nextFloat() * .6f) / 7)
                val far = l * (.1f + .12f * random.nextFloat()) * (1 - (1 - s) * (1 - s))
                drawCircle(Color(0xFFFFEDB8), r * .3f * (1 - s * .6f), target + Offset(cos(a) * far, sin(a) * far + l * .1f * s * s), alpha = 1 - s)
            }
            // Une petite pierre s'échappe et roule derrière.
            val side = -1f - random.nextFloat() * .4f
            val stone = target + Offset(side * l * .3f * s, -l * .12f * sin(s * PI.toFloat()) + l * .4f * s * s)
            drawCircle(Color(0xFF4A3B33), r * .62f, stone, alpha = 1 - s * s)
        }
    }
}

/** Lueurs qui montent à la fin. */
internal fun DrawScope.lights(shown: Float, time: Float, from: Offset, height: Float) {
    if (shown <= 0) return
    val random = Random(21)
    repeat(26) { i ->
        val x = from.x + (random.nextFloat() - .5f) * w * .95f
        val speed = .05f + random.nextFloat() * .06f
        val rise = (random.nextFloat() + shown * .5f + time * speed) % 1f
        val fade = sin(rise * PI.toFloat()) * shown
        val at = Offset(x + sin(time + i) * w * .01f, from.y - height * rise)
        val r = w * (.004f + .005f * random.nextFloat())
        drawCircle(Color(0xFFFFE9A8), r * 2.6f, at, alpha = .25f * fade)
        drawCircle(Color(0xFFFFFBEA), r, at, alpha = .95f * fade)
    }
}
