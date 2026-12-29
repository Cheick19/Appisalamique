package app.rafiq.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/* Scènes de la nuit : le ciel qui s'emplit, la tempête qui se calme et les lanternes. */

/** « Elles emplissent ce qui est entre les cieux et la terre » : chaque perle fait monter dix lueurs. */
internal fun DrawScope.fillingSky(s: Stage) {
    val l = s.unit(w)
    val ground = s.top + s.height * .84f
    val day = s.rise
    val sun = Offset(w * .47f, ground - s.height * .16f * day)
    fun night(a: Long, b: Long, c: Long) = lerp(s.mix(a, b), Color(c), day)
    drawRect(Brush.verticalGradient(listOf(night(0xFF070C28, 0xFF18225C, 0xFF6FA4D6), night(0xFF101742, 0xFF35408A, 0xFFE9C69E), night(0xFF262A5C, 0xFF7763A6, 0xFFFFDF9C)), endY = ground))
    // Traînée d'étoiles, de plus en plus nette
    val band = Random(6)
    repeat(120) { i ->
        val t = band.nextFloat(); val off = (band.nextFloat() + band.nextFloat() - 1) * .13f; val r = w * .003f * (.5f + band.nextFloat())
        val own = pass(s.progress, i / 150f, i / 150f + .1f)
        if (own > 0) drawCircle(Color(0xFFDCE3FF), r, Offset(w * (t * 1.1f - .05f), lerp(ground * .82f, ground * .05f, t) + ground * off), alpha = .8f * own * (1 - .6f * day))
    }
    drawRect(s.grain)
    sunburst(sun, day, s.time)
    val stars = Random(14)
    repeat(110) { i ->
        val at = Offset(w * stars.nextFloat(), ground * (.02f + .9f * stars.nextFloat())); val r = w * (.003f + .006f * stars.nextFloat())
        val own = pass(s.progress * 1.04f, i / 110f, i / 110f + .04f)
        if (own <= 0) return@repeat
        val twinkle = .75f + .25f * sin(s.time * 1.6f + i)
        if (i % 4 == 0) {
            drawCircle(Color(0xFFFFE9A8), r * 4.5f, at, alpha = .16f * own * twinkle)
            for ((dx, dy) in listOf(1f to 0f, 0f to 1f)) drawLine(Color(0xFFFFF6DD), at - Offset(dx, dy) * r * 3.4f * own, at + Offset(dx, dy) * r * 3.4f * own, r * .4f, StrokeCap.Round, alpha = .8f * twinkle)
        }
        drawCircle(Color(0xFFFFF9E6), r * own, at, alpha = twinkle)
    }
    val line = ground / h
    val far = lerp(s.mix(0xFF1B2050, 0xFF4A4688), Color(0xFFB79A72), day); val near = lerp(s.mix(0xFF121638, 0xFF2C2D60), Color(0xFF7D8A4E), day)
    hill(line - .035f, line - .01f, line - .055f, far, 1f)
    val trunk = lerp(Color(0xFF14183A), Color(0xFF7A5238), day); val leaf = lerp(Color(0xFF171C44), Color(0xFF55803F), day)
    palm(w * .1f, ground + l * .02f, l * .48f, l * .05f, trunk, leaf, 1f); palm(w * .2f, ground + l * .02f, l * .34f, -l * .03f, trunk, leaf, 1f); palm(w * .9f, ground + l * .02f, l * .42f, -l * .05f, trunk, leaf, 1f)
    hill(line, line - .015f, line, near, 1f)
    // Bassin de pierre où tombe la perle
    val basin = Offset(w * .47f, ground - l * .02f); val a = l * .27f
    val stone = lerp(s.mix(0xFF3A3F70, 0xFF6E6A9C), Color(0xFFC9A77A), day)
    drawPath(Path().apply { moveTo(basin.x - a, basin.y); cubicTo(basin.x - a * .8f, basin.y + a * .62f, basin.x + a * .8f, basin.y + a * .62f, basin.x + a, basin.y); close() }, stone)
    drawRoundRect(stone, Offset(basin.x - a * .3f, basin.y + a * .4f), Size(a * .6f, a * .3f), CornerRadius(a * .06f))
    drawRoundRect(stone, Offset(basin.x - a * .5f, basin.y + a * .64f), Size(a, a * .14f), CornerRadius(a * .06f))
    drawOval(lerp(stone, Color.White, .3f), Offset(basin.x - a, basin.y - a * .17f), Size(a * 2, a * .34f))
    drawOval(Brush.horizontalGradient(listOf(Color(0xFF6FA7D6), Color(0xFFFFF0B8), Color(0xFF6FA7D6)), basin.x - a, basin.x + a), Offset(basin.x - a * .88f, basin.y - a * .125f), Size(a * 1.76f, a * .25f))
    val halo = a * (.8f + 1.4f * s.progress)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0B8), Color(0x00FFE9A8)), basin, halo), halo, basin, alpha = (.2f + .45f * s.progress) * (1 - .8f * day))
    s.drops.forEach { d ->
        val t = d.landed.coerceAtMost(1f)
        if (t > 0) { val each = Random(d.id); repeat(10) { k ->
            val to = Offset(w * (.04f + .92f * (k + each.nextFloat()) / 10), lerp(s.top, basin.y, .5f * each.nextFloat()))
            val e = 1 - (1 - t) * (1 - t)
            val at = Offset(lerp(basin.x, to.x, e), lerp(basin.y, to.y, e) - sin(t * PI.toFloat()) * l * .08f)
            drawCircle(Color(0xFFFFE08A), l * .035f, at, alpha = .35f * (1 - t * .6f)); drawCircle(Color(0xFFFFFBEB), l * .014f, at, alpha = 1 - t * t * .7f)
        } }
    }
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, ground), s.height)
    beadString(s.value, s.size, s.drops, s.top, basin, l, w * .47f)
}

/** Une barque vide dans la nuit et la tempête. Tout se calme peu à peu, puis le jour vient. Pas d'éclair qui clignote. */
internal fun DrawScope.calmingStorm(s: Stage) {
    val l = s.unit(w)
    val horizon = s.top + s.height * .5f
    val rough = 1 - pass(s.progress, 0f, .95f)
    val sun = Offset(w * .68f, horizon - s.height * .13f * s.rise)
    fun color(a: Long, b: Long, c: Long) = lerp(s.mix(a, b), Color(c), s.rise)
    drawRect(Brush.verticalGradient(listOf(color(0xFF0E1226, 0xFF24336E, 0xFF86BEE0), color(0xFF1D2338, 0xFF4B5796, 0xFFF3DDB4), color(0xFF363B4E, 0xFF8F83B0, 0xFFFFDC96)), endY = horizon))
    dots(51, 60, 0f, .02f, 1f, horizon / h * .95f, w * .004f, listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF)), pass(s.progress, .35f, 1f) * (1 - s.rise))
    drawRect(s.grain)
    // Lune, cachée puis dégagée
    val moon = Offset(w * .3f, s.top + s.height * .3f); val m = l * .1f
    val clear = pass(s.progress, .3f, .8f) * (1 - s.rise)
    for (i in 3 downTo 1) drawCircle(Color(0xFFCFD8FF), m * (1 + i * .5f), moon, alpha = .09f * clear)
    drawCircle(Color(0xFFFFF3CF), m, moon, alpha = clear)
    sunburst(sun, s.rise, s.time)
    for ((i, c) in listOf(Triple(.05f, .16f, .17f), Triple(.4f, .22f, .18f), Triple(.78f, .28f, .17f), Triple(.2f, .36f, .15f), Triple(.62f, .38f, .14f)).withIndex()) {
        val (x, y, r) = c; val away = (if (x < .5f) -1 else 1) * (1 - rough) * .45f
        cloud(w * (x + away + .02f * rough * sin(s.time * .9f + i)), s.top + s.height * y, w * r * .72f, s.mix(0xFF2C3146, 0xFF7C85B4), 1 - pass(s.progress, .3f + i * .08f, .75f + i * .06f))
    }
    // Pluie poussée par le vent
    val rain = Random(4)
    if (rough > .05f) repeat(52) { i ->
        val x = rain.nextFloat() * 1.4f; val first = rain.nextFloat(); val t = (first + s.time * 1.1f) % 1f
        val at = Offset(w * (x - .3f * t), lerp(s.top + s.height * .2f, h, t))
        drawLine(Color(0xFFB9C7DE), at, at + Offset(-l * .035f, l * .1f), l * .007f, StrokeCap.Round, alpha = .5f * rough * sin(t * PI.toFloat()))
    }
    drawRect(Brush.verticalGradient(listOf(color(0xFF33405A, 0xFF5D70A8, 0xFFBDE3DC), color(0xFF141C30, 0xFF1F2C5C, 0xFF2B8AA3)), startY = horizon, endY = h), Offset(0f, horizon), Size(w, h - horizon))
    fun y(row: Float) = horizon + (h - horizon) * (.03f + .16f * row)
    fun swell(row: Float, x: Float) = l * (.012f + .085f * rough) * (.35f + .22f * row) * sin(x / w * (11 - row * 1.3f) + s.time * (.6f + .9f * rough) + row * 1.9f)
    fun wave(row: Int) {
        val k = row / 6f
        val tone = lerp(color(0xFF3B4A66, 0xFF5669A6, 0xFF8FD3D0), color(0xFF141C30, 0xFF22316A, 0xFF1F7F9A), k)
        val crest = Path()
        drawPath(Path().apply {
            for (i in 0..36) { val x = w * i / 36; val at = y(row.toFloat()) + swell(row.toFloat(), x); if (i == 0) { moveTo(x, at); crest.moveTo(x, at) } else { lineTo(x, at); crest.lineTo(x, at) } }
            lineTo(w, h); lineTo(0f, h); close()
        }, tone, alpha = .92f)
        drawPath(crest, Color.White, alpha = .16f + .3f * rough + .2f * s.rise, style = Stroke(l * (.006f + .008f * k * rough)))
    }
    for (row in 0..1) wave(row)
    // Reflet de la lune, puis du soleil
    val glow = Offset(lerp(moon.x, sun.x, s.rise), 0f)
    for (i in 0 until 14) {
        val at = horizon + (h - horizon) * (.03f + i * .055f); val half = w * (.03f + .007f * i) * (.6f + .4f * sin(i * 2.3f + s.time * 1.3f)) * (1 + s.rise)
        drawLine(Color(0xFFFFF4C9), Offset(glow.x - half, at), Offset(glow.x + half, at), l * .013f, StrokeCap.Round, alpha = .7f * maxOf(clear * .7f, s.rise))
    }
    val bx = w * lerp(.36f, .56f, pass(s.progress, 0f, 1f))
    boat(Offset(bx, y(2f) + swell(2f, bx) + l * .02f), l * .52f, .25f + .55f * pass(s.progress, .3f, 1f), (3f + 15f * rough) * sin(s.time * (.8f + .8f * rough)) * (if (rough < .02f) .6f else 1f) - 8f * rough)
    for (row in 2..5) wave(row)
    val target = Offset(w * .47f, y(3.6f))
    ripples(s, target, l * 1.3f)
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, h * .92f), s.height)
    beadString(s.value, s.size, s.drops, s.top, target, l, w * .47f)
}

/** Une cour la nuit : les lanternes s'allument l'une après l'autre, puis le jour entre par les arcs. */
internal fun DrawScope.lanterns(s: Stage) {
    val l = s.unit(w)
    val floor = s.top + s.height * .82f
    val day = s.rise
    val lit = pass(s.progress, 0f, 1f)
    fun color(a: Long, b: Long, c: Long) = lerp(s.mix(a, b), Color(c), day)
    // Dehors
    drawRect(Brush.verticalGradient(listOf(color(0xFF0C1236, 0xFF1C2560, 0xFF8CC4E4), color(0xFF1E2450, 0xFF5A5490, 0xFFFFE2A6)), endY = floor))
    dots(61, 60, 0f, .1f, 1f, floor / h, w * .004f, listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF)), 1 - day)
    sunburst(Offset(w * .5f, floor - s.height * .2f), day, s.time)
    hill(floor / h - .02f, floor / h - .045f, floor / h - .02f, color(0xFF141A40, 0xFF343263, 0xFFA9B577), 1f)
    // Mur percé de trois arcs
    val wall = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, floor))
        for (i in -1..1) {
            val c = w * (.5f + i * .345f); val a = w * .135f; val spring = floor - s.height * .34f; val tip = spring - a * 1.35f
            moveTo(c - a, floor); lineTo(c - a, spring); cubicTo(c - a * 1.12f, spring - a * .75f, c - a * .35f, spring - a * 1.05f, c, tip); cubicTo(c + a * .35f, spring - a * 1.05f, c + a * 1.12f, spring - a * .75f, c + a, spring); lineTo(c + a, floor); close()
        }
    }
    drawPath(wall, Brush.verticalGradient(listOf(color(0xFF1B1D3C, 0xFF4A3A52, 0xFFEBCFA2), color(0xFF2A2A4C, 0xFF8A6358, 0xFFD9AE78)), endY = floor))
    drawPath(wall, color(0xFF3A3B66, 0xFFC79A62, 0xFFFFF0C8), style = Stroke(l * .014f), alpha = .9f)
    drawRect(Brush.verticalGradient(listOf(color(0xFF24264A, 0xFF7A5750, 0xFFDDB987), color(0xFF13152F, 0xFF3C2C3E, 0xFFB98C5C)), startY = floor, endY = h), Offset(0f, floor), Size(w, h - floor))
    for (i in -6..6) drawLine(color(0xFF33365E, 0xFF9A7360, 0xFFF3D7A6), Offset(w * .5f + i * w * .1f, floor), Offset(w * .5f + i * w * .24f, h), l * .006f, alpha = .5f)
    for (k in listOf(.0f, .2f, .5f)) drawLine(color(0xFF33365E, 0xFF9A7360, 0xFFF3D7A6), Offset(0f, floor + (h - floor) * k), Offset(w, floor + (h - floor) * k), l * .006f, alpha = .5f)
    if (s.dark) drawRect(Color(0xFF0A1030), alpha = .28f * (1 - day))
    drawRect(s.grain)

    fun lantern(c: Offset, size: Float, light: Float, swing: Float) {
        val at = c + Offset(swing, 0f)
        val brass = lerp(Color(0xFF4A4160), Color(0xFFC08A3E), .35f + .65f * light)
        drawLine(brass, Offset(c.x, 0f), at - Offset(0f, size * 1.05f), size * .05f)
        if (light > 0) drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD98A), Color(0x00FFC76B)), at, size * 3.6f), size * 3.6f, at, alpha = .8f * light * (.93f + .07f * sin(s.time * 3 + c.x)))
        drawPath(Path().apply { moveTo(at.x - size * .42f, at.y - size * .55f); quadraticTo(at.x, at.y - size * 1.25f, at.x + size * .42f, at.y - size * .55f); close() }, brass)
        val glass = Path().apply { moveTo(at.x - size * .42f, at.y - size * .55f); lineTo(at.x + size * .42f, at.y - size * .55f); lineTo(at.x + size * .55f, at.y + size * .05f); lineTo(at.x + size * .34f, at.y + size * .62f); lineTo(at.x - size * .34f, at.y + size * .62f); lineTo(at.x - size * .55f, at.y + size * .05f); close() }
        drawPath(glass, lerp(Color(0xFF2D2F58), Color(0xFFFFE7A6), light))
        if (light > 0) drawOval(Color.White, at - Offset(size * .13f, size * .3f), Size(size * .26f, size * .55f), alpha = light)
        drawPath(glass, brass, style = Stroke(size * .08f))
        drawLine(brass, at - Offset(0f, size * .55f), at + Offset(0f, size * .62f), size * .05f)
        drawRoundRect(brass, at + Offset(-size * .4f, size * .6f), Size(size * .8f, size * .16f), CornerRadius(size * .05f))
    }
    val spots = listOf(Triple(.155f, .5f, .7f), Triple(.845f, .56f, .7f), Triple(.33f, .4f, .55f), Triple(.67f, .46f, .55f), Triple(.05f, .36f, .5f), Triple(.95f, .42f, .5f))
    spots.forEachIndexed { i, (x, y, k) -> lantern(Offset(w * x, s.top + s.height * y), l * .15f * k, pass(s.progress, .1f + i * .14f, .2f + i * .14f), sin(s.time * .7f + i * 1.3f) * l * .006f) }
    // Un livre ouvert sur son support, au pied de la grande lanterne
    val book = Offset(w * .5f, floor + (h - floor) * .1f); val b = l * .2f
    drawOval(Brush.radialGradient(listOf(Color(0xFFFFD98A), Color(0x00FFC76B)), book, l * .7f), book - Offset(l * .7f, l * .2f), Size(l * 1.4f, l * .4f), alpha = .6f * lit)
    val wood = lerp(Color(0xFF3B2C3C), Color(0xFF8A5A34), .25f + .75f * maxOf(lit, day))
    for (side in listOf(-1f, 1f)) drawLine(wood, book + Offset(side * b * .75f, b * .62f), book + Offset(-side * b * .75f, -b * .25f), b * .13f, StrokeCap.Round)
    val page = lerp(Color(0xFF6E6A8C), Color(0xFFFFF6DE), .15f + .85f * maxOf(lit, day))
    for (side in listOf(-1f, 1f)) {
        drawPath(Path().apply { moveTo(book.x, book.y - b * .05f); quadraticTo(book.x + side * b * .5f, book.y - b * .42f, book.x + side * b, book.y - b * .3f); lineTo(book.x + side * b, book.y - b * .16f); quadraticTo(book.x + side * b * .5f, book.y - b * .26f, book.x, book.y + b * .1f); close() }, page)
        drawLine(wood, book, book + Offset(side * b, -b * .16f), b * .05f, StrokeCap.Round)
    }
    val main = Offset(w * .5f, s.top + s.height * .56f)
    lantern(main, l * .17f, .12f + .88f * lit, 0f)
    lights(pass(s.end, .3f, 1f), s.time, Offset(w * .5f, floor), s.height)
    beadString(s.value, s.size, s.drops, s.top, main - Offset(0f, l * .17f), l, w * .44f)
}
