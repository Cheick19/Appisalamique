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

private operator fun Offset.plus(o: Pair<Float, Float>) = Offset(x + o.first, y + o.second)

/** Ciel lourd au début, clair à la fin. [ground] : hauteur du sol. [time] en secondes, pour les nuages. */
private fun DrawScope.clearingSky(progress: Float, end: Float, time: Float, top: Float, ground: Float, dark: Boolean, grain: Brush) {
    fun mix(from: Long, to: Long) = lerp(Color(from), Color(to), pass(progress, 0f, 1f))
    drawRect(Brush.verticalGradient(listOf(mix(0xFF4B5672, 0xFF8CC0DE), mix(0xFF7E8299, 0xFFF3E2BF), mix(0xFFA49C9F, 0xFFFBD9A0)), endY = ground))
    // La lumière est devant lui, au bout du chemin.
    val sun = Offset(w * (.88f - .06f * end), ground - w * (.1f + .12f * progress + .22f * pass(end, .2f, 1f)))
    val glow = w * (.5f + .5f * progress + .5f * end)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3CF), Color(0x00FFF3CF)), sun, glow), glow, sun, alpha = .25f + .6f * progress)
    drawCircle(Color(0xFFFFFBEB), w * .07f, sun, alpha = .2f + .8f * progress)
    val height = ground - top
    // Les nuages s'écartent et pâlissent.
    for ((i, c) in listOf(Triple(.12f, .16f, .15f), Triple(.45f, .06f, .18f), Triple(.8f, .2f, .16f), Triple(.62f, .36f, .12f), Triple(.22f, .4f, .11f)).withIndex()) {
        val (x, y, r) = c
        val away = (if (i % 2 == 0) -1 else 1) * progress * .35f
        val shown = 1 - pass(progress, .15f + i * .12f, .5f + i * .12f)
        cloud(w * (x + away + .012f * sin(time * .35f + i * 1.7f)), top + height * y, w * r * .8f, mix(0xFF5C6480, 0xFFFFFFFF), shown)
    }
    nightVeil(dark, progress, end)
    drawRect(grain)
    sunburst(sun, pass(end, .15f, .95f), time)
    val line = ground / h
    // Les collines sont devant la lumière.
    fun land(from: Long, to: Long) = lerp(mix(from, to), Color(0xFF0A1030), if (dark) .4f * (1 - .9f * pass(end, .1f, .8f)) else 0f)
    hill(line - .09f, line - .05f, line - .11f, land(0xFF73708A, 0xFFB9B98A), 1f)
    hill(line - .03f, line - .06f, line - .025f, land(0xFF686680, 0xFF9DAF78), 1f)
}

/** Le chemin défile d'un pas par zikr. */
private fun DrawScope.path(progress: Float, steps: Float, stride: Float, ground: Float, veil: Float) {
    fun mix(from: Long, to: Long) = lerp(lerp(Color(from), Color(to), pass(progress, 0f, 1f)), Color(0xFF0A1030), veil)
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
    clearingSky(progress, end, time, top, ground, dark, grain)
    lights(pass(end, .3f, 1f), time, Offset(w * .5f, ground), height)
    path(progress, value, l * .3f, ground, if (dark) .4f * (1 - .9f * pass(end, .1f, .8f)) else 0f)

    val up = pass(end, .12f, .55f)
    val dua = pass(end, .5f, .95f)
    // Un coup sur le sac le fait fléchir un instant.
    val hit = drops.hit()
    val bend = lerp(lerp(1.02f, .5f, progress), .03f, up)
    // En mode sombre, la silhouette reste lisible sur la nuit.
    val night = if (dark) 1 - pass(end, .1f, .8f) else 0f
    val body = lerp(Color(0xFF26304F), Color(0xFF131A33), night)
    val behind = lerp(Color(0xFF3C4870), Color(0xFF2B355A), night)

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

    val mouth = sack.copy(y = sack.y - r)
    // À chaque perle, une petite pierre s'échappe et roule derrière.
    drops.forEach { d ->
        val s = d.landed.coerceAtMost(1f)
        if (s >= 0) drawCircle(Color(0xFF4A3B33), l * .026f, mouth + Offset(-(1f + Random(d.id).nextFloat() * .4f) * l * .3f * s, -l * .12f * sin(s * PI.toFloat()) + l * .4f * s * s), alpha = 1 - s * s)
    }
    beadString(value, size, drops, top, mouth, l, w * .47f)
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
