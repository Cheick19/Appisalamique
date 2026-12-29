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
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/* Scènes de la terre : l'arbre, la pluie et le lever du soleil. */

/** Une petite fleur sur sa tige. */
private fun DrawScope.flower(at: Offset, size: Float, petal: Color, stem: Color, shown: Float) {
    if (shown <= 0) return
    val top = at - Offset(0f, size * 2.4f * shown)
    drawLine(stem, at, top, size * .28f, StrokeCap.Round)
    for (k in 0..4) { val a = 2 * PI.toFloat() * k / 5 - PI.toFloat() / 2; drawCircle(petal, size * .52f * shown, top + Offset(cos(a), sin(a)) * size * .55f * shown) }
    drawCircle(Color(0xFFFFE9A8), size * .36f * shown, top)
}

private val PETALS = listOf(Color(0xFFF3A9A0), Color(0xFFFFF2D8), Color(0xFFF2C75C), Color(0xFFD9C3EA), Color(0xFFE88A5A))

/** « Une bonne parole est comme un bon arbre » : il grandit à chaque zikr, racines fermes et branches hautes. */
internal fun DrawScope.goodTree(s: Stage) {
    val l = s.unit(w)
    val ground = s.top + s.height * .84f
    val sun = Offset(w * .5f, ground - s.height * (.12f + .28f * s.rise))
    sky(s, s.mix(0xFF56718F, 0xFF86C0E0), s.mix(0xFF93A5AC, 0xFFDDE9D2), s.mix(0xFFC4B89E, 0xFFFFE6AE), ground, sun)
    val line = ground / h
    hill(line - .08f, line - .03f, line - .07f, s.land(0xFF8C9488, 0xFFA9C08A), 1f)
    hill(line, line - .008f, line, s.land(0xFF8A7355, 0xFF7FA653), 1f)
    drawRect(Brush.verticalGradient(listOf(s.land(0xFF6F573E, 0xFF7A5B3A), s.land(0xFF4A3829, 0xFF4E3826)), startY = ground + l * .1f, endY = h), Offset(0f, ground + l * .1f), Size(w, h))

    val grown = pass(s.progress, 0f, 1f)
    val base = Offset(w * .5f, ground + l * .03f)
    val bark = s.shade(Color(0xFF6B4A2E))
    // Racines, visibles sous la terre
    val roots = Random(5)
    for (i in 0 until 9) {
        val side = (i - 4) / 4f
        val long = l * (.18f + .5f * roots.nextFloat()) * (.15f + .85f * grown)
        drawPath(Path().apply {
            moveTo(base.x + side * l * .03f, base.y)
            quadraticTo(base.x + side * long * .9f, base.y + l * .08f, base.x + side * long * 1.5f, base.y + long * (.5f + .35f * (1 - side * side)))
        }, s.shade(Color(0xFFA67C50)), style = Stroke(l * .02f * (.3f + .7f * grown), cap = StrokeCap.Round))
    }
    // Branches : chacune se divise en deux, et pousse après celle qui la porte.
    val leaves = ArrayList<Triple<Offset, Float, Int>>()
    val random = Random(12)
    fun branch(from: Offset, angle: Float, length: Float, depth: Int) {
        val turn = (random.nextFloat() - .5f) * .3f; val left = .42f + random.nextFloat() * .22f; val right = .42f + random.nextFloat() * .22f; val k = .74f + random.nextFloat() * .1f
        val own = pass(s.progress, depth * .1f - .12f, depth * .1f + .3f)
        val lean = angle + turn * minOf(depth, 1) + sin(s.time * .8f + depth) * .006f * depth
        val to = from + Offset(sin(lean), -cos(lean)) * length * own
        if (own > 0) drawLine(bark, from, to, l * .072f * (1 - depth * .15f) * (.25f + .75f * grown), StrokeCap.Round)
        // Les premières feuilles, près du tronc, tombent quand les branches ont poussé.
        if (depth == 1 && own > 0) leaves += Triple(to, own * (1 - pass(s.progress, .25f, .45f)), 33)
        if (depth >= 2 && own > 0) leaves += Triple(to, own, depth * 31 + leaves.size)
        // Les tirages au sort restent les mêmes à toutes les tailles : l'arbre pousse sans changer de forme.
        if (depth < 5) { branch(to, lean - left, length * k, depth + 1); branch(to, lean + right, length * k, depth + 1) }
    }
    branch(base, 0f, minOf(l * .32f, s.height * .175f), 0)
    val greens = listOf(0xFF4F8A4B, 0xFF6BA354, 0xFF87B862, 0xFF3F7848).map { s.shade(Color(it)) }
    leaves.forEach { (at, own, seed) -> drawCircle(greens[seed % 4], l * (.045f + .012f * (seed % 3)) * minOf(1f, own * 3) * (.55f + .45f * grown), at, alpha = .88f) }
    // Fruits, sur la fin
    leaves.forEachIndexed { i, (at, _, seed) ->
        val ripe = pass(s.progress, .62f + (i % 12) * .02f, .76f + (i % 12) * .02f)
        if (i % 4 == 1 && ripe > 0) {
            if (s.rise > 0) drawCircle(Color(0xFFFFF0B8), l * .035f, at, alpha = .5f * s.rise)
            drawCircle(s.shade(if (seed % 2 == 0) Color(0xFFE9A13B) else Color(0xFFD9603F)), l * .02f * ripe, at + Offset(0f, l * .015f))
        }
    }
    // Jeune pousse, avant l'arbre
    val sprout = 1 - pass(s.progress, .08f, .22f)
    if (sprout > 0) for (side in listOf(-1f, 1f)) drawPath(Path().apply {
        val tip = base - Offset(0f, l * (.07f + .3f * s.progress)); moveTo(tip.x, tip.y)
        quadraticTo(tip.x + side * l * .07f, tip.y - l * .07f, tip.x + side * l * .1f, tip.y - l * .02f); quadraticTo(tip.x + side * l * .05f, tip.y + l * .015f, tip.x, tip.y); close()
    }, greens[1], alpha = sprout)
    drawLine(greens[0], base, base - Offset(0f, l * .07f), l * .014f, StrokeCap.Round, alpha = sprout)
    val grass = Random(8)
    repeat(22) { i ->
        val at = Offset(w * grass.nextFloat(), ground + l * (.02f + .06f * grass.nextFloat()))
        val own = pass(s.progress, .1f + i * .03f, .25f + i * .03f)
        if (i % 3 == 0) flower(at, l * .02f, s.shade(PETALS[i % 5]), greens[0], own)
        else for (a in -1..1) drawLine(greens[1], at, at + Offset(a * l * .02f, -l * .045f * own), l * .009f, StrokeCap.Round, alpha = own)
    }
    ripples(s, base, l)
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, ground), s.height)
    beadString(s.value, s.size, s.drops, s.top, base, l, w * .47f)
}

/** La pluie sur une terre sèche : la miséricorde qu'Allah répand après le désespoir. */
internal fun DrawScope.mercyRain(s: Stage) {
    val l = s.unit(w)
    val ground = s.top + s.height * .66f
    val sun = Offset(w * .3f, ground - s.height * (.1f + .2f * s.rise))
    sky(s, s.mix(0xFFC79A68, 0xFF7DB9DC), s.mix(0xFFDDB886, 0xFFC6E2E6), s.mix(0xFFEED3A4, 0xFFFFEBBE), ground, sun)
    // Arc-en-ciel de la fin
    val bow = pass(s.end, .35f, 1f)
    if (bow > 0) listOf(0xFFE39A8E, 0xFFF0C48A, 0xFFF3E5A2, 0xFFA9CFA0, 0xFF93BBD8, 0xFFB3A5CF).forEachIndexed { i, c ->
        val r = w * (.52f - i * .02f)
        drawArc(Color(c), 180f, 180f * bow, false, Offset(w * .58f - r, ground - r * .92f), Size(2 * r, 2 * r), style = Stroke(w * .02f), alpha = .75f * bow)
    }
    val line = ground / h
    hill(line - .05f, line - .02f, line - .06f, s.land(0xFFC79660, 0xFF93B87C), 1f)
    drawRect(Brush.verticalGradient(listOf(s.land(0xFFC08D55, 0xFF7DAC56), s.land(0xFF94663B, 0xFF4F8748)), startY = ground, endY = h), Offset(0f, ground - 1), Size(w, h - ground + 1))
    fun depth(k: Float) = ground + (h - ground) * k

    // Terre craquelée, qui se referme
    val dry = 1 - pass(s.progress, .1f, .6f)
    val cracks = Random(3)
    repeat(20) { i ->
        val k = .06f + .9f * (i / 4 + .6f * cracks.nextFloat()) / 5; var at = Offset(w * ((i % 4 + .7f * cracks.nextFloat()) / 4), depth(k))
        val turns = List(4) { cracks.nextFloat() }
        if (dry > 0) turns.forEachIndexed { i, t ->
            val next = at + Offset(l * (.05f + .05f * k), l * .16f * (t - .5f) * (.3f + k))
            drawLine(s.shade(Color(0xFF6B4527)), at, next, l * (.006f + .008f * k), StrokeCap.Round, alpha = .75f * dry)
            if (i == 1) drawLine(s.shade(Color(0xFF6B4527)), next, next + Offset(l * .03f, l * .09f * (.3f + k)), l * (.005f + .006f * k), StrokeCap.Round, alpha = .75f * dry)
            at = next
        }
    }
    // L'eau se rassemble
    val pond = pass(s.progress, .12f, .95f)
    val water = Offset(w * .44f, depth(.36f)); val wide = w * .46f * (.18f + .82f * pond); val tall = (h - ground) * .17f * (.18f + .82f * pond)
    if (pond > 0) {
        drawOval(s.shade(Color(0xFF5C8A4E)), water - Offset(wide * 1.05f, tall * 1.12f), Size(wide * 2.1f, tall * 2.24f), alpha = pond)
        drawOval(Brush.verticalGradient(listOf(lerp(s.shade(Color(0xFFA6DCE4)), Color(0xFFFFF3C4), .6f * s.rise), s.shade(Color(0xFF3F9BB4))), water.y - tall, water.y + tall), water - Offset(wide, tall), Size(wide * 2, tall * 2), alpha = minOf(1f, pond * 3))
        for (i in 0 until 5) {
            val y = water.y + tall * (i - 2) * .32f; val half = wide * (.2f + .1f * (i % 3)); val x = water.x + sin(s.time * .7f + i * 2) * wide * .12f + (i % 2 - .5f) * wide * .5f
            drawLine(Color.White, Offset(x - half, y), Offset(x + half, y), l * .008f, StrokeCap.Round, alpha = (.35f + .4f * s.rise) * pond)
        }
    }
    // Herbe et fleurs, des bords vers le milieu
    val seeds = Random(11)
    repeat(64) { i ->
        val k = seeds.nextFloat(); val x = w * seeds.nextFloat(); val at = Offset(x, depth(.03f + .92f * k)); val big = .5f + .9f * k
        val inWater = ((at.x - water.x) / (w * .5f)).let { it * it } + ((at.y - water.y) / ((h - ground) * .19f)).let { it * it } < 1
        val own = pass(s.progress, .16f + i * .01f, .3f + i * .01f)
        if (inWater || own <= 0) return@repeat
        val green = s.shade(Color(if (i % 2 == 0) 0xFF3E7D42 else 0xFF66A04E))
        if (i % 3 == 0) flower(at, l * .024f * big, s.shade(PETALS[i % 5]), green, own)
        else for (a in -1..1) drawLine(green, at, at + Offset(a * l * .025f * big + sin(s.time + i) * l * .004f, -l * .07f * big * own), l * .012f * big, StrokeCap.Round)
    }
    // Nuages : ils arrivent, donnent leur pluie, puis s'ouvrent.
    val come = pass(s.progress, 0f, .22f)
    val leave = pass(s.end, .05f, .6f)
    val wet = come * (1 - leave) * (1 - .55f * pass(s.progress, .75f, 1f))
    val rain = Random(2)
    repeat(46) { i ->
        val x = w * (rain.nextFloat() * 1.1f - .05f); val speed = .8f + .5f * rain.nextFloat(); val first = rain.nextFloat()
        val fall = (first + s.time * speed) % 1f
        val from = s.top + s.height * .2f; val y = lerp(from, depth(.1f + .7f * first), fall)
        drawLine(s.shade(Color(0xFFE4F3FA)), Offset(x, y), Offset(x - l * .012f, y + l * .07f), l * .009f, StrokeCap.Round, alpha = .75f * wet * sin(fall * PI.toFloat()))
    }
    for ((i, c) in listOf(Triple(.12f, .17f, .13f), Triple(.48f, .24f, .14f), Triple(.86f, .33f, .13f)).withIndex()) {
        val (x, y, r) = c; val side = if (i == 0) -1f else if (i == 2) 1f else .4f
        cloud(w * (x + side * (.7f * (1 - come) + .5f * leave) + .01f * sin(s.time * .4f + i)), s.top + s.height * y, w * r * .72f, lerp(s.shade(Color(0xFF8D99AD)), Color.White, .55f * s.progress + .45f * s.rise), come * (1 - .6f * leave))
    }
    ripples(s, water, l)
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, h * .92f), s.height)
    beadString(s.value, s.size, s.drops, s.top, water, l, w * .47f)
}

/** « Plus aimées que tout ce sur quoi le soleil se lève » : la nuit s'en va, le village s'éveille. */
internal fun DrawScope.sunrise(s: Stage) {
    val l = s.unit(w)
    val ground = s.top + s.height * .72f
    val p = s.progress
    val sun = Offset(w * .36f, ground + l * .06f - s.height * (.34f * pass(p, .05f, 1f) + .06f * s.rise))
    drawRect(Brush.verticalGradient(listOf(s.mix(0xFF16204E, 0xFF74B4DE), s.mix(0xFF3C437F, 0xFFF6D3A2), s.mix(0xFF7C6292, 0xFFFFCB7A)), endY = ground))
    dots(41, 50, 0f, .02f, 1f, ground / h, w * .004f, listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF)), 1 - pass(p, .1f, .6f))
    nightVeil(s.dark, p, s.end)
    drawRect(s.grain)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE3A1), Color(0x00FFD98A)), sun, w * (.35f + .45f * p)), w * (.35f + .45f * p), sun, alpha = .25f + .7f * p)
    sunburst(sun, .3f * pass(p, .4f, 1f) + .7f * s.rise, s.time)
    drawCircle(lerp(Color(0xFFFFB35C), Color(0xFFFFFBEB), pass(p, .2f, 1f)), l * .11f, sun)
    val line = ground / h
    hill(line - .02f, line - .055f, line - .1f, s.land(0xFF3A3F72, 0xFFC9A079), 1f)
    hill(line + .01f, line - .02f, line - .03f, s.land(0xFF2E3462, 0xFF9DB06F), 1f)
    // Village de terre et sa mosquée
    val wall = s.land(0xFF3B3558, 0xFFC98F5B); val shadow = s.land(0xFF282445, 0xFF96623A)
    val y = ground + l * .02f; val u = l * .1f
    // Les fenêtres s'éteignent quand le jour vient.
    val lamp = lerp(Color(0xFFFFCB6B), shadow, pass(p, .35f, .8f))
    for ((x, a, b) in listOf(Triple(.6f, 1.7f, 1.3f), Triple(.7f, 1.4f, 1.8f), Triple(.93f, 1.8f, 1.4f))) {
        drawRoundRect(Brush.horizontalGradient(listOf(wall, shadow), w * x - u * a * .2f, w * x + u * a), Offset(w * x - u * a / 2, y - u * b), Size(u * a, u * b + u * .3f), CornerRadius(u * .12f))
        drawRoundRect(lamp, Offset(w * x - u * .18f, y - u * b * .66f), Size(u * .36f, u * .46f), CornerRadius(u * .18f))
    }
    val mosque = w * .815f
    drawRoundRect(Brush.horizontalGradient(listOf(wall, shadow), mosque - u, mosque + u * 1.6f), Offset(mosque - u * 1.1f, y - u * 1.5f), Size(u * 2.2f, u * 1.8f), CornerRadius(u * .1f))
    drawArc(wall, 180f, 180f, true, Offset(mosque - u * .75f, y - u * 2.25f), Size(u * 1.5f, u * 1.5f))
    drawRoundRect(wall, Offset(mosque + u * 1.05f, y - u * 3.6f), Size(u * .5f, u * 3.8f), CornerRadius(u * .1f))
    drawPath(Path().apply { moveTo(mosque + u * .95f, y - u * 3.55f); lineTo(mosque + u * 1.3f, y - u * 4.3f); lineTo(mosque + u * 1.65f, y - u * 3.55f); close() }, shadow)
    drawRoundRect(lamp, Offset(mosque - u * .25f, y - u * .8f), Size(u * .5f, u * 1f), CornerRadius(u * .25f))
    palm(w * .52f, ground + l * .05f, l * .42f, l * .04f, s.land(0xFF2B2447, 0xFF8A5E3C), s.land(0xFF2C3358, 0xFF5E8A4A), 1f)
    drawRect(Brush.verticalGradient(listOf(s.land(0xFF2A3058, 0xFF8FB45C), s.land(0xFF1D2244, 0xFF4F8A4B)), startY = ground, endY = h), Offset(0f, ground + l * .04f), Size(w, h))
    // Les fleurs s'ouvrent quand la lumière les atteint, les plus proches de la perle d'abord.
    val target = Offset(w * .4f, ground + s.height * .13f)
    val seeds = Random(23)
    val spots = List(46) { i -> Triple(Offset(w * seeds.nextFloat(), ground + l * .12f + (h - ground) * .85f * seeds.nextFloat()), .7f + .6f * seeds.nextFloat(), i) }.sortedBy { (it.first - target).getDistance() }
    spots.forEachIndexed { rank, (at, big, i) ->
        val own = pass(p, rank * .018f, rank * .018f + .1f)
        flower(at, l * .026f * big, s.shade(PETALS[i % 5]), s.land(0xFF3B5A55, 0xFF3F7D42), .3f + .7f * own)
    }
    ripples(s, target, l)
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, h * .92f), s.height)
    beadString(s.value, s.size, s.drops, s.top, target, l, w * .47f)
}
