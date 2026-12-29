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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * Une silhouette sans visage gravit une montagne, un pas par zikr, d'après « quand nous montions, nous disions Allâhu akbar ».
 * Les nuages, d'abord au-dessus, finissent sous ses pieds.
 */
internal fun DrawScope.climb(s: Stage) {
    val l = s.unit(w) * .82f
    val x0 = w * .38f; val foot = s.top + s.height * .8f
    val stride = l * .26f; val slope = .36f
    val summit = s.size * stride + l * .12f
    /** Le sol sous [x] : la pente, puis le sommet plat, puis l'autre versant. */
    fun ground(x: Float): Float {
        val u = x - x0 + s.value * stride
        val high = foot - (summit - s.value * stride) * slope
        return when { u < summit -> foot - (x - x0) * slope; u < summit + w * .34f -> high; else -> high + (u - summit - w * .34f) * .5f }
    }
    val sun = Offset(w * .8f, s.top + s.height * (.62f - .06f * s.rise))
    sky(s, s.mix(0xFF4C5F80, 0xFF6EB1DE), s.mix(0xFF8494A8, 0xFFCBE4EC), s.mix(0xFFB6B3B0, 0xFFFFE9B8), foot, sun)
    // Montagnes lointaines, qui descendent à mesure que l'on monte
    val down = s.height * .34f * s.progress
    for ((k, tone) in listOf(0f to s.land(0xFF6C7A92, 0xFF9DB6CC), 1f to s.land(0xFF56657F, 0xFF7F9FB4))) {
        val y = foot - s.height * (.16f - .1f * k) + down * (.8f + .5f * k); val shift = -s.progress * w * (.1f + .12f * k)
        for ((x, half, tall) in listOf(Triple(.12f, .34f, .26f), Triple(.52f, .3f, .2f), Triple(.98f, .36f, .3f), Triple(1.35f, .3f, .22f))) {
            val c = w * (x + k * .12f) + shift; val peak = y - s.height * tall * (1 - .3f * k)
            drawPath(Path().apply { moveTo(c - w * half, h); lineTo(c - w * half, y); lineTo(c, peak); lineTo(c + w * half, y); lineTo(c + w * half, h); close() }, tone)
            val d = .22f; val side = w * half * d; val low = peak + (y - peak) * d
            drawPath(Path().apply { moveTo(c - side, low); lineTo(c, peak); lineTo(c + side, low); lineTo(c + side * .4f, low - side * .22f); lineTo(c, low + side * .12f); lineTo(c - side * .45f, low - side * .2f); close() }, s.shade(Color.White), alpha = .85f)
        }
    }
    val white = lerp(s.shade(Color(0xFFC9D3E0)), Color.White, .5f * s.progress)
    for ((i, c) in listOf(Triple(.15f, .2f, .11f), Triple(.62f, .3f, .12f), Triple(.95f, .16f, .11f), Triple(.35f, .42f, .1f), Triple(.8f, .5f, .13f)).withIndex()) {
        val (x, y, r) = c
        cloud(w * (x - .1f * s.progress + .012f * sin(s.time * .4f + i)), s.top + s.height * (y + .62f * s.progress), w * r * .75f, white, .92f)
    }
    // La pente
    val rock = Path().apply { moveTo(0f, h); for (i in 0..60) { val x = w * i / 60; lineTo(x, ground(x)) }; lineTo(w, h); close() }
    drawPath(rock, Brush.verticalGradient(listOf(s.land(0xFF6A6470, 0xFFA98B66), s.land(0xFF3F3B49, 0xFF6A5140)), startY = foot - s.height * .3f, endY = h))
    drawPath(Path().apply { for (i in 0..60) { val x = w * i / 60; if (i == 0) moveTo(x, ground(x)) else lineTo(x, ground(x)) } }, s.land(0xFF8E8894, 0xFFE3C592), style = Stroke(l * .022f, join = StrokeJoin.Round))
    val stones = Random(4)
    repeat(26) { i ->
        val deep = stones.nextFloat(); val span = w * 1.2f; val far = stones.nextFloat() * span - s.value * stride
        val x = far - floor(far / span) * span - w * .1f; val y = ground(x) + l * (.06f + .6f * deep)
        if (i % 4 == 0 && deep < .4f) for (a in -1..1) drawLine(s.land(0xFF5E6B56, 0xFF7C9B4F), Offset(x, ground(x)), Offset(x + a * l * .025f, ground(x) - l * .05f), l * .011f, StrokeCap.Round)
        else drawOval(s.land(0xFF57525F, 0xFF8A6D50), Offset(x, y), Size(l * (.05f + .08f * deep), l * .03f), alpha = .7f)
    }

    // Derrière la silhouette : une lueur sur la tête ferait penser à un œil.
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, foot), s.height)

    // La silhouette
    val up = pass(s.end, .1f, .5f); val dua = pass(s.end, .4f, .9f)
    val night = if (s.dark) 1 - pass(s.end, .1f, .8f) else 0f
    val body = lerp(Color(0xFF26304F), Color(0xFF10162C), night); val behind = lerp(Color(0xFF3C4870), Color(0xFF27304F), night)
    val bend = lerp(.42f, .03f, up); val phase = s.value * PI.toFloat(); val swing = .4f * (1 - up)
    fun dir(a: Float, length: Float) = Offset(sin(a), -cos(a)) * length
    fun leg(p: Float): Pair<Offset, Offset> {
        val thigh = PI.toFloat() + sin(p) * swing - bend * .5f; val shin = thigh + bend * .7f + maxOf(0f, cos(p)) * .7f * (1 - up)
        return dir(thigh, l * .24f).let { it to it + dir(shin, l * .24f) }
    }
    val legs = listOf(leg(phase + PI.toFloat()), leg(phase))
    val hip = Offset(x0, legs.minOf { ground(x0 + it.second.x) - it.second.y } - l * .035f)
    val shoulder = hip + dir(bend, l * .33f); val head = shoulder + dir(bend * .7f, l * .15f)
    fun limb(color: Color, thick: Float, vararg xy: Float) = drawPath(Path().apply { moveTo(xy[0], xy[1]); for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1]) }, color, style = Stroke(l * thick, cap = StrokeCap.Round, join = StrokeJoin.Round))
    fun drawLeg(color: Color, i: Int) = legs[i].let { (k, f) -> limb(color, .075f, hip.x, hip.y, hip.x + k.x, hip.y + k.y, hip.x + f.x, hip.y + f.y, hip.x + f.x + l * .055f, hip.y + f.y - l * .012f * (1 - up)) }
    val walk = Offset(l * (.2f + .05f * sin(phase) * (1 - up)), l * .09f)
    fun arm(color: Color, shift: Float) {
        val elbow = Offset(lerp(l * .07f, l * .05f, dua) + shift, l * .16f)
        val hand = Offset(lerp(walk.x, l * .18f + shift, dua), lerp(walk.y, l * .035f, dua))
        limb(color, .055f, shoulder.x, shoulder.y, shoulder.x + elbow.x, shoulder.y + elbow.y, shoulder.x + hand.x, shoulder.y + hand.y)
    }
    drawLeg(behind, 0); arm(behind, l * .035f)
    // Le bâton, posé à terre à l'arrivée
    val grip = shoulder + walk; val tip = Offset(grip.x + l * .06f, ground(grip.x + l * .06f))
    val wood = s.shade(Color(0xFF8A5E3C))
    if (dua < .4f) drawLine(wood, tip, grip + Offset(-l * .03f, -l * .14f), l * .022f, StrokeCap.Round, alpha = 1 - dua / .4f)
    drawLeg(body, 1)
    limb(body, .125f, hip.x, hip.y, shoulder.x, shoulder.y); limb(body, .05f, shoulder.x, shoulder.y, head.x, head.y); drawCircle(body, l * .072f, head)
    arm(body, 0f)
    // La perle éclaire le pas suivant.
    val tx = w * .56f; val target = Offset(tx, ground(tx))
    beadString(s.value, s.size, s.drops, s.top, target, l / .82f, w * .47f)
}
