package app.rafiq.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Paysages du tasbih, dessinés par l'application : ils se complètent à mesure que l'on compte.
 * Ni personne ni animal, et rien qui prétende représenter le Paradis.
 */

const val SCENES = 3
fun isNightScene(scene: Int) = scene == 1

/** Grain de papier, très léger. */
fun paperGrain(): Brush {
    val random = Random(7)
    val size = 128
    val pixels = IntArray(size * size) { if (random.nextBoolean()) (random.nextInt(26) shl 24) else (random.nextInt(26) shl 24) or 0xFFFFFF }
    val image: ImageBitmap = createBitmap(size, size).apply { setPixels(pixels, 0, size, 0, 0, size, size) }.asImageBitmap()
    return ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
}

/** [progress] de 0 à 1. En mode sombre, les scènes de jour passent au crépuscule. */
fun DrawScope.scene(scene: Int, progress: Float, dark: Boolean, grain: Brush) {
    // Dix éléments, qui arrivent l'un après l'autre.
    fun part(i: Int): Float { val x = (progress * 10 - i).coerceIn(0f, 1f); return 1 - (1 - x) * (1 - x) }
    when (scene) {
        0 -> river(::part)
        1 -> desertNight(::part)
        else -> lake(::part)
    }
    if (dark && !isNightScene(scene)) drawRect(Color(0xFF0A1030), alpha = .58f)
    drawRect(grain)
}

internal val DrawScope.w get() = size.width
internal val DrawScope.h get() = size.height

/** Colline : une ligne ondulée de [left] à [right] (fractions de la hauteur), remplie jusqu'en bas. */
internal fun DrawScope.hill(left: Float, middle: Float, right: Float, color: Color, shown: Float) {
    if (shown <= 0) return
    val drop = (1 - shown) * h * .12f
    drawPath(Path().apply {
        moveTo(0f, left * h + drop)
        cubicTo(w * .3f, (2 * middle - left) * h + drop, w * .6f, (2 * middle - right) * h + drop, w, right * h + drop)
        lineTo(w, h); lineTo(0f, h); close()
    }, color, alpha = shown)
}

internal fun DrawScope.halo(center: Offset, radius: Float, color: Color) {
    for (i in 3 downTo 1) drawCircle(color, radius * (1 + i * .42f), center, alpha = .16f)
    drawCircle(color, radius, center)
}

internal fun DrawScope.palm(x: Float, y: Float, height: Float, lean: Float, trunk: Color, leaf: Color, shown: Float) {
    if (shown <= 0) return
    val top = Offset(x + lean * shown, y - height * shown)
    drawPath(Path().apply { moveTo(x, y); quadraticTo(x + lean * .1f, y - height * .6f * shown, top.x, top.y) }, trunk, style = Stroke(height * .055f, cap = StrokeCap.Round))
    for (a in listOf(-168f, -140f, -112f, -68f, -40f, -12f)) {
        val angle = a * PI.toFloat() / 180
        val length = height * .42f * shown
        val end = Offset(top.x + cos(angle) * length, top.y + sin(angle) * length * .55f + length * .28f)
        val control = Offset(top.x + cos(angle) * length * .6f, top.y + sin(angle) * length * .75f)
        drawPath(Path().apply {
            moveTo(top.x, top.y); quadraticTo(control.x, control.y, end.x, end.y)
            quadraticTo(control.x, control.y + length * .26f, top.x, top.y); close()
        }, leaf)
    }
}

internal fun DrawScope.cloud(x: Float, y: Float, r: Float, color: Color, shown: Float) {
    if (shown <= 0) return
    listOf(Triple(-1.2f, .2f, .7f), Triple(-.35f, -.15f, 1f), Triple(.65f, .05f, .8f), Triple(1.4f, .3f, .55f)).forEach { (dx, dy, k) ->
        drawCircle(color, r * k * shown, Offset(x + dx * r, y + dy * r), alpha = .85f * shown)
    }
}

internal fun DrawScope.dots(seed: Int, count: Int, left: Float, top: Float, right: Float, bottom: Float, radius: Float, colors: List<Color>, shown: Float) {
    val random = Random(seed)
    repeat(count) { i ->
        val at = Offset(w * (left + (right - left) * random.nextFloat()), h * (top + (bottom - top) * random.nextFloat()))
        val r = radius * (.5f + random.nextFloat())
        // Les points arrivent un à un.
        val own = (shown * count - i).coerceIn(0f, 1f)
        if (own > 0) drawCircle(colors[i % colors.size], r * own, at)
    }
}

/** Un fleuve du Sahel : baobab, palmiers, mosquée en terre et pirogue. */
private fun DrawScope.river(part: (Int) -> Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF3B98A), Color(0xFFF9DDB4), Color(0xFFFBEBCF))))
    halo(Offset(w * .72f, h * .36f), w * .1f, Color(0xFFFFF4D8))
    hill(.52f, .49f, .51f, Color(0xFFE5B27C), part(0))
    hill(.55f, .57f, .54f, Color(0xFFD69A62), part(1))
    // Mosquée en terre
    part(5).let { p ->
        if (p > 0) {
            val earth = Color(0xFFB2703E); val shade = Color(0xFF8C5530)
            val base = h * .575f; val u = w * .036f
            fun tower(x: Float, width: Float, height: Float) {
                val t = base - height * p
                drawPath(Path().apply {
                    moveTo(x - width / 2, base); lineTo(x - width * .36f, t); quadraticTo(x, t - width * .7f * p, x + width * .36f, t); lineTo(x + width / 2, base); close()
                }, earth)
                if (p > .6f) for (row in 1..3) for (side in listOf(-1, 1)) {
                    val y = t + height * .2f * row
                    drawLine(shade, Offset(x + side * width * .1f, y), Offset(x + side * width * .3f, y), u * .16f)
                }
            }
            drawRoundRect(earth, Offset(w * .06f, base - u * 2.4f * p), Size(u * 8.4f, u * 2.4f * p), CornerRadius(u * .3f))
            tower(w * .1f, u * 1.7f, u * 4.4f); tower(w * .212f, u * 2.1f, u * 6f); tower(w * .325f, u * 1.7f, u * 4.4f)
            drawRoundRect(shade, Offset(w * .212f - u * .45f, base - u * 1.5f * p), Size(u * .9f, u * 1.5f * p), CornerRadius(u * .45f))
        }
    }
    hill(.575f, .6f, .57f, Color(0xFFC1874F), part(1))
    // Fleuve
    part(2).let { p ->
        if (p > 0) {
            drawPath(Path().apply {
                moveTo(w * .62f, h * .588f)
                cubicTo(w * (.35f), h * .66f, w * .75f, h * .74f, w * .25f - w * .1f * p, h * (.6f + .4f * p))
                lineTo(w * .5f + w * .5f * p, h * (.6f + .4f * p))
                cubicTo(w * 1.02f, h * .78f, w * .62f, h * .68f, w * .7f, h * .588f); close()
            }, Color(0xFF6FA9B5), alpha = p)
            for ((x, y, l) in listOf(Triple(.55f, .67f, .07f), Triple(.6f, .72f, .1f), Triple(.55f, .79f, .12f), Triple(.42f, .86f, .14f), Triple(.62f, .91f, .16f), Triple(.4f, .95f, .1f)))
                if (y < .6f + .4f * p) drawLine(Color.White, Offset(w * x, h * y), Offset(w * (x + l), h * y), w * .004f, StrokeCap.Round, alpha = .7f)
        }
    }
    // Baobab
    part(3).let { p ->
        if (p > 0) {
            val x = w * .12f; val y = h * .74f; val s = w * .2f * p; val bark = Color(0xFF7A5238); val leaf = Color(0xFF7D8F4E)
            drawPath(Path().apply {
                moveTo(x - s * .3f, y); quadraticTo(x - s * .12f, y - s * .5f, x - s * .16f, y - s); lineTo(x + s * .16f, y - s); quadraticTo(x + s * .12f, y - s * .5f, x + s * .3f, y); close()
            }, bark)
            for ((dx, dy) in listOf(-.62f to -1.4f, -.28f to -1.62f, .1f to -1.68f, .45f to -1.55f, .72f to -1.32f)) {
                drawLine(bark, Offset(x + dx * s * .15f, y - s * .92f), Offset(x + dx * s, y + dy * s), s * .09f, StrokeCap.Round)
                drawOval(leaf, Offset(x + dx * s - s * .24f, y + dy * s - s * .15f), Size(s * .5f, s * .27f))
            }
        }
    }
    val trunk = Color(0xFF8A5E3C); val leaf = Color(0xFF5E7F4A)
    palm(w * .87f, h * .7f, w * .32f, w * .04f, trunk, leaf, part(4))
    palm(w * .96f, h * .73f, w * .24f, -w * .02f, trunk, leaf, part(4))
    // Pirogue vide au bord de l'eau
    part(6).let { p ->
        if (p > 0) {
            val x = w * .58f; val y = h * .835f; val s = w * .13f
            drawPath(Path().apply { moveTo(x - s, y - s * .2f); quadraticTo(x, y + s * .34f, x + s, y - s * .22f); quadraticTo(x, y + s * .08f, x - s, y - s * .2f); close() }, Color(0xFF5A3825), alpha = p)
        }
    }
    // Herbes de la rive
    part(7).let { p ->
        if (p > 0) for (i in 0 until 16) {
            val x = w * (if (i < 9) .01f + i * .022f else .84f + (i - 9) * .024f); val y = h * (if (i < 9) .9f else .87f) + (i % 3) * h * .02f
            drawLine(Color(0xFF8B9A4A), Offset(x, y), Offset(x + (i % 5 - 2) * w * .008f, y - h * (.035f + (i % 4) * .008f) * p), w * .007f, StrokeCap.Round)
        }
    }
    dots(3, 26, 0f, .77f, .2f, .97f, w * .008f, listOf(Color(0xFFF6E3B4), Color(0xFFE88A5A), Color(0xFFF2B33D)), part(8))
    cloud(w * .2f, h * .34f, w * .06f, Color(0xFFFFF3E0), part(9)); cloud(w * .9f, h * .28f, w * .05f, Color(0xFFFFF3E0), part(9))
}

/** Nuit au désert : dunes, tente, lanterne, et des étoiles de plus en plus nombreuses. */
private fun DrawScope.desertNight(part: (Int) -> Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1238), Color(0xFF26336F), Color(0xFF5B5C96)), endY = h * .7f))
    val star = listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF))
    dots(1, 14, 0f, .02f, 1f, .5f, w * .0035f, star, 1f)
    dots(11, 40, 0f, .02f, 1f, .52f, w * .004f, star, part(1))
    dots(12, 46, 0f, .02f, 1f, .52f, w * .0045f, star, part(4))
    // Croissant
    val c = Offset(w * .8f, h * .36f); val r = w * .075f
    for (i in 1..3) drawCircle(Color(0xFFB9C4FF), r * (1 + i * .55f) * (.7f + .3f * part(9)), c, alpha = .05f + .07f * part(9))
    val moon = Path().apply {
        op(Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }, Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * .42f, -r * .2f), r * .86f)) }, PathOperation.Difference)
    }
    drawPath(moon, Color(0xFFFFEFC2))
    dots(13, 90, .05f, .24f, .62f, .46f, w * .0028f, star, part(8))
    hill(.55f, .52f, .56f, Color(0xFF6E5C80), part(0))
    hill(.62f, .58f, .57f, Color(0xFF7F6278), part(2))
    val trunk = Color(0xFF2B2447); val leaf = Color(0xFF33305A)
    palm(w * .07f, h * .66f, w * .3f, w * .03f, trunk, leaf, part(3)); palm(w * .17f, h * .68f, w * .22f, -w * .02f, trunk, leaf, part(3))
    // Tente
    part(5).let { p ->
        if (p > 0) {
            val x = w * .84f; val y = h * .69f; val s = w * .15f
            drawPath(Path().apply {
                moveTo(x - s, y); quadraticTo(x - s * .4f, y - s * .35f * p, x - s * .3f, y - s * .85f * p); quadraticTo(x, y - s * .6f * p, x + s * .35f, y - s * .8f * p)
                quadraticTo(x + s * .5f, y - s * .3f * p, x + s, y); close()
            }, Color(0xFF9A5A4C))
            drawPath(Path().apply { moveTo(x - s * .32f, y); lineTo(x - s * .02f, y - s * .5f * p); lineTo(x + s * .26f, y); close() }, if (part(6) > 0) Color(0xFFFFC76B) else Color(0xFF41283A))
        }
    }
    hill(.7f, .74f, .68f, Color(0xFF9C6F6C), part(7))
    // Lanterne
    part(6).let { p ->
        if (p > 0) {
            val x = w * .16f; val y = h * .84f; val s = w * .035f
            for (i in 3 downTo 1) drawCircle(Color(0xFFFFC76B), s * i * 2f * p, Offset(x, y), alpha = .12f)
            drawRoundRect(Color(0xFF3A2A35), Offset(x - s, y - s * 1.5f), Size(s * 2, s * 3), CornerRadius(s * .4f), alpha = p)
            drawRoundRect(Color(0xFFFFD98E), Offset(x - s * .65f, y - s * 1.1f), Size(s * 1.3f, s * 2.1f), CornerRadius(s * .3f), alpha = p)
            drawArc(Color(0xFF3A2A35), 180f, 180f, false, Offset(x - s * .7f, y - s * 2.3f), Size(s * 1.4f, s * 1.6f), style = Stroke(s * .2f), alpha = p)
        }
    }
    hill(.88f, .86f, .93f, Color(0xFF7D5563), part(7))
}

/** Après la pluie : montagnes, lac, arbres en fleurs et arc-en-ciel. */
private fun DrawScope.lake(part: (Int) -> Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFA9CBE0), Color(0xFFD7E6E6), Color(0xFFF4EFE0))))
    halo(Offset(w * .2f, h * .35f), w * .085f, Color(0xFFFFFBEA))
    part(9).let { p ->
        if (p > 0) listOf(0xFFE39A8E, 0xFFF0C48A, 0xFFF3E5A2, 0xFFA9CFA0, 0xFF93BBD8, 0xFFB3A5CF).forEachIndexed { i, c ->
            val r = w * (.5f - i * .018f)
            drawArc(Color(c), 180f, 180f * p, false, Offset(w * .56f - r, h * .56f - r), Size(2 * r, 2 * r), style = Stroke(w * .018f), alpha = .75f)
        }
    }
    cloud(w * .84f, h * .31f, w * .07f, Color.White, part(0)); cloud(w * .42f, h * .27f, w * .05f, Color.White, part(0))
    part(1).let { p ->
        if (p > 0) {
            val y = h * .58f
            for ((x, half, top) in listOf(Triple(.16f, .3f, .4f), Triple(.52f, .3f, .44f), Triple(.86f, .32f, .37f))) {
                val peak = y - (y - h * top) * p
                drawPath(Path().apply { moveTo(w * (x - half), y); lineTo(w * x, peak); lineTo(w * (x + half), y); close() }, Color(0xFF8AA3BC), alpha = p)
                val d = .24f
                drawPath(Path().apply { moveTo(w * (x - half * d), peak + (y - peak) * d); lineTo(w * x, peak); lineTo(w * (x + half * d), peak + (y - peak) * d); lineTo(w * x, peak + (y - peak) * d * .7f); close() }, Color.White, alpha = .85f * p)
            }
        }
    }
    hill(.57f, .55f, .565f, Color(0xFF94B49A), part(2))
    // Lac
    part(3).let { p ->
        if (p > 0) {
            drawOval(Color(0xFF7FB4CC), Offset(w * (.5f - .62f * p), h * .62f), Size(w * 1.24f * p, h * .24f), alpha = p)
            for ((x, y, l) in listOf(Triple(.3f, .66f, .1f), Triple(.52f, .69f, .14f), Triple(.24f, .72f, .12f), Triple(.64f, .74f, .1f)))
                drawLine(Color.White, Offset(w * x, h * y), Offset(w * (x + l * p), h * y), w * .004f, StrokeCap.Round, alpha = .75f * p)
        }
    }
    hill(.74f, .8f, .73f, Color(0xFF6F9E72), part(2))
    fun tree(x: Float, y: Float, s: Float, crown: Color, p: Float) {
        if (p <= 0) return
        drawLine(Color(0xFF7A5A44), Offset(w * x, h * y), Offset(w * x, h * y - w * s * .9f * p), w * s * .13f, StrokeCap.Round)
        for ((dx, dy, k) in listOf(Triple(-.38f, -1f, .42f), Triple(.38f, -1f, .42f), Triple(0f, -1.35f, .5f)))
            drawCircle(crown, w * s * k * p, Offset(w * (x + dx * s * p), h * y + w * dy * s * p))
    }
    tree(.09f, .79f, .15f, Color(0xFFF0B8BE), part(4)); tree(.23f, .765f, .1f, Color(0xFFF6D3D0), part(4))
    tree(.91f, .78f, .16f, Color(0xFF5B8C64), part(8)); tree(.77f, .765f, .1f, Color(0xFF76A578), part(8))
    // Roseaux
    part(5).let { p ->
        if (p > 0) for (i in 0 until 9) {
            val x = w * (.4f + i * .027f); val y = h * .815f; val top = y - h * (.035f + (i % 3) * .012f) * p
            drawLine(Color(0xFF4F7F58), Offset(x, y), Offset(x + (i % 3 - 1) * w * .008f, top), w * .006f, StrokeCap.Round)
        }
    }
    hill(.84f, .86f, .83f, Color(0xFF568A5E), part(6))
    val petals = listOf(Color(0xFFFFF2D8), Color(0xFFF3A9A0), Color(0xFFF2C75C), Color(0xFFD9C3EA))
    dots(5, 34, .01f, .86f, .45f, .99f, w * .009f, petals, part(6)); dots(6, 34, .55f, .85f, .99f, .99f, w * .009f, petals, part(7))
}

/** La fin, sur tous les paysages : une lumière douce derrière le chapelet, et des lueurs qui montent. */
fun DrawScope.glow(end: Float, time: Float) {
    if (end <= 0) return
    val center = Offset(w / 2, h * .62f)
    drawCircle(Brush.radialGradient(listOf(Color(0xCCFFF3CF), Color(0x00FFF3CF)), center, w * .8f), w * .8f, center, alpha = end)
    lights(end, time, Offset(w / 2, h * .95f), h * .7f)
}

/**
 * Le chapelet : [count] perles passées à droite, le reste à gauche. Une valeur entre deux entiers fait glisser une perle sur le haut du fil.
 */
fun DrawScope.misbaha(beads: Int, count: Float, center: Offset, radius: Float) {
    val turn = 2 * PI.toFloat()
    val bottom = turn / 4
    val size = minOf(radius * .23f, radius * turn * .74f / beads)
    val step = size / radius
    val gap = radius * .2f / radius + step * .5f
    fun at(angle: Float) = center + Offset(cos(angle), sin(angle)) * radius
    drawCircle(Color(0xFF6B4A2E), radius, center, style = Stroke(size.coerceAtMost(radius * .1f) * .12f))
    // Pompon et perle de départ
    val head = at(bottom); val u = radius * .07f
    val silk = Color(0xFF1F6B57)
    for (i in -3..3) drawLine(silk, head + Offset(i * u * .1f, u * 1.4f), head + Offset(i * u * .24f, u * 4.6f - (i * i) * u * .05f), u * .2f, StrokeCap.Round)
    drawRoundRect(Color(0xFFE2B453), head + Offset(-u * .5f, u * 1f), Size(u, u * .7f), CornerRadius(u * .2f))
    drawOval(Brush.verticalGradient(listOf(Color(0xFFFFF3D6), Color(0xFFD9B77E)), head.y - u * 1.3f, head.y + u * 1.2f), head - Offset(u * .75f, u * 1.3f), Size(u * 1.5f, u * 2.5f))
    fun bead(angle: Float) {
        val c = at(angle); val r = size * .5f
        drawCircle(Color.Black, r * 1.04f, c + Offset(r * .12f, r * .26f), alpha = .22f)
        drawCircle(Brush.radialGradient(0f to Color(0xFFFBD9A0), .45f to Color(0xFFCB8742), 1f to Color(0xFF7A431C), center = c - Offset(r * .35f, r * .4f), radius = r * 1.6f), r, c)
        rotate(angle * 180 / PI.toFloat(), c) {
            drawArc(Color(0xFF6A3916), -60f, 120f, false, c - Offset(r * 1.25f, r * .8f), Size(r * 1.6f, r * 1.6f), style = Stroke(r * .09f), alpha = .55f)
        }
        drawCircle(Color.White, r * .16f, c - Offset(r * .36f, r * .42f), alpha = .7f)
    }
    val done = count.toInt().coerceIn(0, beads); val part = count - done
    for (i in 0 until done) bead(bottom - gap - i * step)
    val left = beads - done
    for (i in 0 until left) {
        val from = bottom + gap + i * step
        if (i == left - 1 && part > 0) bead(from + (turn + bottom - gap - done * step - from) * part) else bead(from)
    }
}
