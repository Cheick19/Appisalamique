package app.rafiq.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import app.rafiq.domain.Grove
import kotlin.math.abs
import kotlin.random.Random

/*
 * Le jardin : un dessin pour encourager, fait par l'application.
 * Ni personne ni animal, et rien qui prétende représenter le Paradis.
 */

const val PLACES = 3

/** Largeur sur hauteur du dessin. */
const val GARDEN_RATIO = 1.02f

enum class GardenSky(val top: Color, val bottom: Color, val shade: Color) {
    DAWN(Color(0xFF8FA6D6), Color(0xFFF8D3B4), Color(0x22303A78)),
    DAY(Color(0xFF8EC3E6), Color(0xFFEAF3EA), Color(0x00000000)),
    SUNSET(Color(0xFF8A6FA8), Color(0xFFFBC48D), Color(0x2A5A2A50)),
    NIGHT(Color(0xFF0B1238), Color(0xFF3B4788), Color(0x8C0A1030)),
}

private class Ground(val far: Color, val back: Color, val front: Color, val near: Color, val leaf: List<Color>, val petals: List<Color>)

private val grounds = listOf(
    // Au bord du fleuve
    Ground(
        Color(0xFFD9B48A), Color(0xFFBFB777), Color(0xFF9FAE62), Color(0xFF87994F), listOf(Color(0xFF6E8F45), Color(0xFF7F9F4C), Color(0xFF5B7C40)),
        listOf(Color(0xFFF2B33D), Color(0xFFE5704B), Color(0xFFFFF0D0), Color(0xFFD94F70)),
    ),
    // L'oasis
    Ground(
        Color(0xFFE6BE90), Color(0xFFE0B27A), Color(0xFFB9B06A), Color(0xFF93A257), listOf(Color(0xFF7D9A6A), Color(0xFF93AD79), Color(0xFF668558)),
        listOf(Color(0xFFFFFFFF), Color(0xFFF3A9A0), Color(0xFFF2C75C), Color(0xFFC98BD0)),
    ),
    // Les collines après la pluie
    Ground(
        Color(0xFF9DB6BE), Color(0xFF93B788), Color(0xFF74A56C), Color(0xFF5C9159), listOf(Color(0xFFF0B3BE), Color(0xFF3F7D4C), Color(0xFFF7D2D6)),
        listOf(Color(0xFFFFF2D8), Color(0xFFF08A8A), Color(0xFFB9A1E0), Color(0xFFF2C75C)),
    ),
)

/** Milieu de la rivière à la hauteur [y], de l'horizon vers nous. */
private fun course(y: Float): Float {
    val t = ((y - .44f) / .56f).coerceIn(0f, 1f)
    return .55f + .16f * t * (1 - t) * 4 * (.5f - t) * 2 - .1f * t
}

private fun wide(y: Float) = .008f + .1f * ((y - .44f) / .56f).coerceIn(0f, 1f).let { it * it }

/** Le chemin, à droite. */
private fun trail(y: Float) = .7f + .24f * ((y - .55f) / .45f).coerceIn(0f, 1f)

/**
 * [index] : rang du jardin, qui donne son paysage. [grown] : part de chaque élément déjà poussée, de 0 à 1.
 * [festive] : guirlande de lanternes et croissant du Ramadan.
 */
fun DrawScope.garden(index: Int, grown: (Grove) -> Float, sky: GardenSky, festive: Boolean, grain: Brush) {
    val place = Math.floorMod(index, PLACES)
    val ground = grounds[place]
    val night = sky == GardenSky.NIGHT
    fun part(grove: Grove, i: Int, of: Int): Float { val x = (grown(grove) * of - i).coerceIn(0f, 1f); return 1 - (1 - x) * (1 - x) }
    /** Ce qui est loin est plus petit. */
    fun near(y: Float) = .3f + .7f * ((y - .45f) / .5f).coerceIn(0f, 1f)

    // Ciel
    drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom), endY = h * .5f))
    when (sky) {
        GardenSky.NIGHT -> {
            dots(1, 46, 0f, .01f, 1f, .38f, w * .0035f, listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF)), 1f)
            crescent(Offset(w * .82f, h * .14f), w * .05f)
        }
        else -> {
            val height = when (sky) { GardenSky.DAY -> .13f; GardenSky.DAWN -> .33f; else -> .34f }
            halo(Offset(w * (if (sky == GardenSky.DAWN) .22f else .8f), h * height), w * .045f, Color(0xFFFFF6DC))
            cloud(w * .3f, h * .15f, w * .035f, Color.White, .8f); cloud(w * .62f, h * .22f, w * .028f, Color.White, .7f)
            if (festive) crescent(Offset(w * .5f, h * .12f), w * .035f)
        }
    }

    // Terre
    if (place == 2) for ((x, half, top) in listOf(Triple(.12f, .3f, .27f), Triple(.45f, .28f, .31f), Triple(.84f, .34f, .24f)))
        drawPath(Path().apply { moveTo(w * (x - half), h * .47f); lineTo(w * x, h * top); lineTo(w * (x + half), h * .47f); close() }, lerp(ground.far, sky.bottom, .25f))
    hill(.4f, .37f, .41f, ground.far, 1f)
    hill(.45f, .43f, .44f, ground.back, 1f)
    hill(.6f, .56f, .585f, ground.front, 1f)
    hill(.84f, .8f, .82f, ground.near, 1f)

    // Rivière : elle descend de l'horizon vers nous.
    val length = grown(Grove.RIVER).let { (it * 2f).coerceAtMost(1f) }
    if (length > 0) {
        val end = .44f + .57f * length
        val steps = 28
        fun ys(i: Int) = .44f + (end - .44f) * i / steps
        fun bank(side: Int, extra: Float) = Path().apply {
            for (i in 0..steps) { val y = ys(i); val x = course(y) - side * (wide(y) + extra); if (i == 0) moveTo(w * x, h * y) else lineTo(w * x, h * y) }
            for (i in steps downTo 0) { val y = ys(i); lineTo(w * (course(y) + side * (wide(y) + extra)), h * y) }
            close()
        }
        drawPath(bank(1, .008f), lerp(ground.near, Color(0xFFF1DDB0), .55f))
        drawPath(bank(1, 0f), Brush.verticalGradient(listOf(Color(0xFFA9D3DE), Color(0xFF4F97B4)), h * .44f, h))
        for (i in 0 until 12) {
            val y = .52f + i * .042f
            if (y < end - .02f) { val x = course(y) + (i % 3 - 1) * wide(y) * .5f; val l = wide(y) * .32f; drawLine(Color.White, Offset(w * (x - l), h * y), Offset(w * (x + l), h * y), w * .0035f, StrokeCap.Round, alpha = .6f) }
        }
    }

    // Tout ce qui est debout se dessine de l'horizon vers nous.
    val items = mutableListOf<Pair<Float, () -> Unit>>()
    fun put(y: Float, draw: () -> Unit) { items += y to draw }

    listOf(.38f to .69f, .84f to .63f, .09f to .6f, .43f to .51f, .7f to .89f, .69f to .515f, .03f to .88f, .24f to .48f, .49f to .47f).forEachIndexed { i, (x, y) ->
        val p = part(Grove.TREES, i, 9)
        if (p > 0) put(y) { tree(place, i, w * x, h * y, w * .2f * near(y) * (.3f + .7f * p), ground, p) }
    }
    listOf(.95f to .64f, .02f to .54f, .77f to .56f, .16f to .5f, .88f to .5f).forEachIndexed { i, (x, y) ->
        val p = part(Grove.PALMS, i, 5)
        if (p > 0) put(y) {
            val tall = w * .3f * near(y)
            palm(w * x, h * y, tall, w * .02f * (if (i % 2 == 0) -1 else 1), Color(0xFF8A5E3C), Color(0xFF55793F), .25f + .75f * p)
            if (p > .7f) for (k in -1..1) drawCircle(Color(0xFFB5542A), tall * .035f, Offset(w * x + w * .02f * (if (i % 2 == 0) -1 else 1) + k * tall * .06f, h * y - tall * .9f + abs(k) * tall * .02f))
        }
    }
    val works = listOf(.29f to .55f, .21f to .68f, .13f to .77f, .22f to .93f, .32f to .82f)
    works.forEachIndexed { i, (x, y) ->
        val p = part(Grove.WORKS, i, 5)
        if (p > 0) put(y) { work(i, w * x, h * y, w * .1f * near(y).coerceAtLeast(.5f), p, ground) }
    }
    // Pierres plates du chemin, puis une lanterne de temps en temps
    val lamps = mutableListOf<Triple<Offset, Float, Float>>()
    for (i in 0 until 12) {
        val y = .99f - i * .036f
        val p = part(Grove.LIGHTS, i, 12)
        if (p <= 0) continue
        val s = w * .036f * near(y) * p
        put(y - .3f) { drawOval(Color(0xFFE6D9BD), Offset(w * trail(y) + (i % 2) * s * .6f - s, h * y - s * .4f), Size(s * 2, s * .8f)) }
        if (i % 3 == 1) {
            val foot = Offset(w * (trail(y) - .05f * near(y)), h * y)
            lamps += Triple(foot, w * .022f * near(y), p)
            put(y) { lantern(foot, w * .022f * near(y), p) }
        }
    }
    val random = Random(40 + index)
    var i = 0
    while (i < 44) {
        val y = .6f + .39f * random.nextFloat(); val x = random.nextFloat(); val kind = random.nextInt(100)
        // Pas dans l'eau, ni sur le chemin.
        if (abs(x - course(y)) < wide(y) + .025f || abs(x - trail(y)) < .05f) continue
        val p = part(Grove.FLOWERS, i++, 44)
        if (p > 0) put(y) { flower(w * x, h * y, w * .034f * near(y) * (.4f + .6f * p), ground.petals[kind % ground.petals.size], kind) }
    }
    // Roseaux et nénuphars, quand la rivière est arrivée
    for (k in 0 until 6) {
        val p = part(Grove.RIVER, k + 6, 12)
        if (p <= 0) continue
        val y = .62f + k * .06f; val side = if (k % 2 == 0) -1 else 1
        put(y) {
            val x = course(y) + side * (wide(y) + .006f); val s = w * .06f * near(y) * p
            for (b in -1..1) drawLine(Color(0xFF55793F), Offset(w * x + b * s * .16f, h * y), Offset(w * x + b * s * .32f, h * y - s * (1 - abs(b) * .25f)), s * .09f, StrokeCap.Round)
            val c = Offset(w * (course(y) - side * wide(y) * .4f), h * y); val r = s * .3f
            drawOval(Color(0xFF6E9C58), c - Offset(r, r * .45f), Size(r * 2, r * .9f)); drawCircle(Color(0xFFFFE3EA), r * .36f, c - Offset(0f, r * .2f))
        }
    }
    items.sortedBy { it.first }.forEach { it.second() }

    drawRect(sky.shade)
    if (night) lamps.forEach { (foot, s, p) -> glow(foot - Offset(0f, s * 2.6f), s, p) }
    if (festive) {
        val string = Path().apply { moveTo(0f, h * .04f); quadraticTo(w * .25f, h * .13f, w * .5f, h * .05f); quadraticTo(w * .75f, h * -.01f + h * .13f, w, h * .04f) }
        drawPath(string, Color(0xFF5A4630), style = Stroke(w * .003f))
        listOf(.1f to .067f, .25f to .088f, .4f to .072f, .6f to .072f, .75f to .083f, .9f to .063f).forEach { (x, y) ->
            val at = Offset(w * x, h * y + w * .035f)
            if (night) glow(at, w * .016f, 1f)
            lantern(at + Offset(0f, w * .03f), w * .013f, 1f, pole = false)
        }
    }
    drawRect(grain)
}

private fun DrawScope.crescent(c: Offset, r: Float) {
    drawCircle(Color(0xFFFFF1C9), r * 1.9f, c, alpha = .12f)
    drawPath(Path().apply {
        op(Path().apply { addOval(Rect(c, r)) }, Path().apply { addOval(Rect(c + Offset(r * .42f, -r * .2f), r * .86f)) }, PathOperation.Difference)
    }, Color(0xFFFFEFC2))
}

private fun DrawScope.glow(c: Offset, s: Float, p: Float) {
    for (i in 4 downTo 1) drawCircle(Color(0xFFFFC76B), s * i * 1.7f * p, c, alpha = .13f)
    drawCircle(Color(0xFFFFE7AE), s * .7f * p, c)
}

private fun DrawScope.lantern(foot: Offset, s: Float, p: Float, pole: Boolean = true) {
    val metal = Color(0xFF5B4636)
    val c = foot - Offset(0f, s * 2.6f * p)
    if (pole) drawLine(metal, foot, c, s * .35f, StrokeCap.Round)
    drawRoundRect(metal, c - Offset(s * .8f, s * 1.1f), Size(s * 1.6f, s * 2.2f), CornerRadius(s * .4f))
    drawRoundRect(Color(0xFFFFD98E), c - Offset(s * .5f, s * .75f), Size(s, s * 1.5f), CornerRadius(s * .25f))
}

private fun DrawScope.shadow(x: Float, y: Float, half: Float) = drawOval(Color.Black, Offset(x - half, y - half * .16f), Size(half * 2, half * .34f), alpha = .13f)

/** Un arbre du paysage : baobab ou acacia, olivier, arbre en fleurs. */
private fun DrawScope.tree(place: Int, i: Int, x: Float, y: Float, s: Float, ground: Ground, p: Float) {
    val leaf = ground.leaf[i % ground.leaf.size]
    val lit = lerp(leaf, Color.White, .18f)
    val bark = Color(0xFF7D5A41)
    shadow(x, y, s * .5f)
    when {
        place == 0 && i % 3 == 0 -> {
            drawPath(Path().apply {
                moveTo(x - s * .24f, y); quadraticTo(x - s * .1f, y - s * .4f, x - s * .13f, y - s * .8f); lineTo(x + s * .13f, y - s * .8f); quadraticTo(x + s * .1f, y - s * .4f, x + s * .24f, y); close()
            }, bark)
            for ((dx, dy) in listOf(-.55f to -1.1f, -.25f to -1.3f, .1f to -1.36f, .4f to -1.24f, .62f to -1.04f)) {
                drawLine(bark, Offset(x + dx * s * .15f, y - s * .74f), Offset(x + dx * s, y + dy * s), s * .07f, StrokeCap.Round)
                drawOval(leaf, Offset(x + dx * s - s * .25f, y + dy * s - s * .14f), Size(s * .52f, s * .28f))
                drawOval(lit, Offset(x + dx * s - s * .16f, y + dy * s - s * .12f), Size(s * .28f, s * .11f))
            }
        }
        place == 0 -> {
            // Acacia : un parasol
            for (dx in listOf(-.35f, 0f, .35f)) drawPath(Path().apply { moveTo(x, y); quadraticTo(x, y - s * .5f, x + dx * s, y - s * .95f) }, bark, style = Stroke(s * .07f, cap = StrokeCap.Round))
            drawOval(leaf, Offset(x - s * .68f, y - s * 1.15f), Size(s * 1.36f, s * .36f))
            drawOval(leaf, Offset(x - s * .42f, y - s * 1.32f), Size(s * .9f, s * .34f))
            drawOval(lit, Offset(x - s * .3f, y - s * 1.28f), Size(s * .5f, s * .13f))
        }
        else -> {
            drawLine(bark, Offset(x, y), Offset(x, y - s * .7f), s * .11f, StrokeCap.Round)
            for ((dx, dy, k) in listOf(Triple(-.3f, -.8f, .32f), Triple(.3f, -.82f, .33f), Triple(0f, -1.1f, .38f), Triple(0f, -.78f, .3f))) drawCircle(leaf, s * k, Offset(x + dx * s, y + dy * s))
            drawCircle(lit, s * .17f, Offset(x - s * .12f, y - s * 1.2f)); drawCircle(lit, s * .11f, Offset(x + s * .3f, y - s * .92f))
            // Olives, ou fruits
            if (p > .85f) for ((dx, dy) in listOf(-.32f to -.72f, .1f to -.95f, .34f to -.72f, -.08f to -1.22f, .2f to -1.16f))
                drawCircle(if (place == 1) Color(0xFF4B4A3A) else Color(0xFFE05B4B), s * .035f, Offset(x + dx * s, y + dy * s))
        }
    }
}

private fun DrawScope.flower(x: Float, y: Float, s: Float, color: Color, kind: Int) {
    val stem = Color(0xFF4F7440)
    val top = Offset(x + (kind % 3 - 1) * s * .12f, y - s)
    drawLine(stem, Offset(x, y), top, s * .1f, StrokeCap.Round)
    drawLine(stem, Offset(x, y - s * .15f), Offset(x + s * .3f * (if (kind % 2 == 0) 1 else -1), y - s * .5f), s * .1f, StrokeCap.Round)
    if (kind % 4 == 0) {
        // Tulipe
        drawPath(Path().apply {
            moveTo(top.x - s * .3f, top.y - s * .4f); lineTo(top.x - s * .1f, top.y - s * .22f); lineTo(top.x, top.y - s * .46f); lineTo(top.x + s * .1f, top.y - s * .22f); lineTo(top.x + s * .3f, top.y - s * .4f)
            quadraticTo(top.x + s * .34f, top.y + s * .18f, top.x, top.y + s * .18f); quadraticTo(top.x - s * .34f, top.y + s * .18f, top.x - s * .3f, top.y - s * .4f); close()
        }, color)
    } else {
        for ((dx, dy) in listOf(0f to -.24f, .23f to -.07f, .14f to .19f, -.14f to .19f, -.23f to -.07f)) drawCircle(color, s * .19f, top + Offset(dx * s, dy * s))
        drawCircle(Color(0xFFF6C445), s * .13f, top)
    }
}

/** Ce qui sert aux autres : une maison en terre, un puits, un potager, un banc, des jarres. */
private fun DrawScope.work(i: Int, x: Float, y: Float, s: Float, p: Float, ground: Ground) {
    val earth = Color(0xFFC08552); val dark = Color(0xFF8C5530); val wood = Color(0xFF8A5E3C)
    val u = s * (.35f + .65f * p)
    if (i != 2) shadow(x, y, u * .7f)
    when (i) {
        0 -> {
            drawRoundRect(earth, Offset(x - u, y - u * 1.1f), Size(u * 2, u * 1.1f), CornerRadius(u * .1f))
            drawRoundRect(dark, Offset(x - u * .2f, y - u * .7f), Size(u * .4f, u * .7f), CornerRadius(u * .2f))
            drawPath(Path().apply { moveTo(x - u * 1.25f, y - u); lineTo(x, y - u * 1.75f); lineTo(x + u * 1.25f, y - u); close() }, Color(0xFFD9B36A))
        }
        1 -> {
            for (side in listOf(-1, 1)) drawLine(wood, Offset(x + side * u * .55f, y - u * .3f), Offset(x + side * u * .55f, y - u * 1.45f), u * .11f, StrokeCap.Round)
            drawLine(Color(0xFFE9DDC2), Offset(x, y - u * 1.4f), Offset(x, y - u * .6f), u * .04f)
            drawPath(Path().apply { moveTo(x - u * .85f, y - u * 1.4f); lineTo(x, y - u * 1.95f); lineTo(x + u * .85f, y - u * 1.4f); close() }, Color(0xFFB2603E))
            drawRoundRect(Color(0xFFB9AE9C), Offset(x - u * .65f, y - u * .65f), Size(u * 1.3f, u * .68f), CornerRadius(u * .16f))
            drawOval(Color(0xFF4F97B4), Offset(x - u * .52f, y - u * .76f), Size(u * 1.04f, u * .24f))
            for (k in -1..1) drawLine(Color(0xFF94897A), Offset(x + k * u * .32f - u * .1f, y - u * .28f), Offset(x + k * u * .32f + u * .1f, y - u * .28f), u * .04f)
        }
        2 -> for (row in 0..2) {
            val ry = y - row * u * .34f
            drawOval(Color(0xFF8A6544), Offset(x - u, ry - u * .1f), Size(u * 2, u * .24f))
            for (k in -2..2) {
                drawCircle(Color(0xFF5E9147), u * .13f * p, Offset(x + k * u * .38f, ry - u * .1f))
                if (p > .6f) drawCircle(Color(0xFFE0563F), u * .055f, Offset(x + k * u * .38f + u * .05f, ry - u * .1f))
            }
        }
        3 -> {
            for (side in listOf(-1, 1)) drawLine(wood, Offset(x + side * u * .75f, y), Offset(x + side * u * .75f, y - u * .85f), u * .12f, StrokeCap.Round)
            drawRoundRect(lerp(wood, Color.White, .15f), Offset(x - u, y - u * .5f), Size(u * 2, u * .16f), CornerRadius(u * .06f))
            drawRoundRect(wood, Offset(x - u * .95f, y - u * .92f), Size(u * 1.9f, u * .2f), CornerRadius(u * .06f))
        }
        else -> for ((dx, k) in listOf(-.42f to .8f, .4f to .62f)) {
            val c = x + dx * u; val r = u * k
            drawOval(earth, Offset(c - r * .5f, y - r * 1.05f), Size(r, r * 1.1f)); drawRoundRect(dark, Offset(c - r * .26f, y - r * 1.22f), Size(r * .52f, r * .2f), CornerRadius(r * .08f))
            drawLine(lerp(earth, Color.White, .35f), Offset(c - r * .4f, y - r * .6f), Offset(c + r * .4f, y - r * .6f), r * .06f)
        }
    }
}
