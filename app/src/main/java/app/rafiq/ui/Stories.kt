package app.rafiq.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import app.rafiq.data.Story

/**
 * Tout ce qu'une scène doit savoir. [value] : zikr dits, sur [size] (entre deux entiers pendant le mouvement).
 * [end] de 0 à 1 : la fin, une fois le nombre atteint. [time] en secondes. [top] : bas du papier où le texte est écrit.
 */
class Stage(
    val value: Float, val size: Int, val drops: List<Drop>, val end: Float, val time: Float,
    val top: Float, val bottom: Float, val dark: Boolean, val grain: Brush,
) {
    val progress = (value / size).coerceIn(0f, 1f)
    val height = bottom - top
    /** La lumière de la fin. */
    val rise = pass(end, .05f, .9f)
    private val veil = if (dark) .42f * (1 - .92f * pass(end, .1f, .8f)) else 0f

    /** Couleur du ciel, du début à la fin du compte. */
    fun mix(from: Long, to: Long) = lerp(Color(from), Color(to), pass(progress, 0f, 1f))
    /** Pour ce qui est devant le ciel : assombri la nuit. */
    fun land(from: Long, to: Long) = shade(mix(from, to))
    fun shade(color: Color) = lerp(color, Color(0xFF0A1030), veil)
    /** Taille des objets. */
    fun unit(width: Float) = minOf(height * .6f, width * .62f)
}

/** Ciel en trois couleurs, voile du soir, grain, puis soleil de la fin. */
internal fun DrawScope.sky(s: Stage, high: Color, middle: Color, low: Color, until: Float, sun: Offset) {
    drawRect(Brush.verticalGradient(listOf(high, middle, low), endY = until))
    nightVeil(s.dark, s.progress, s.end)
    drawRect(s.grain)
    sunburst(sun, s.rise, s.time)
}

/** Ronds de lumière là où une perle a touché, à plat. */
internal fun DrawScope.ripples(s: Stage, target: Offset, l: Float) = s.drops.forEach { d ->
    if (d.landed >= 0) for (ring in 0..2) {
        val t = (d.landed * 1.3f - ring * .18f).coerceIn(0f, 1f)
        if (t > 0) drawOval(Color(0xFFFFF6D5), Offset(target.x - l * .3f * t, target.y - l * .085f * t), Size(l * .6f * t, l * .17f * t), style = androidx.compose.ui.graphics.drawscope.Stroke(l * .014f), alpha = (1 - t) * .9f)
    }
}

fun DrawScope.story(kind: Story, s: Stage) = when (kind) {
    Story.BURDEN -> burden(s.value, s.size, s.drops, s.end, s.time, s.top, s.bottom, s.dark, s.grain)
    Story.SEA -> clearSea(s.value, s.size, s.drops, s.end, s.time, s.top, s.bottom, s.dark, s.grain)
    Story.BALANCE -> balance(s.value, s.size, s.drops, s.end, s.time, s.top, s.bottom, s.dark, s.grain)
    Story.SKY -> fillingSky(s)
    Story.TREE -> goodTree(s)
    Story.RAIN -> mercyRain(s)
    Story.STORM -> calmingStorm(s)
    Story.LANTERNS -> lanterns(s)
    Story.CLIMB -> climb(s)
    Story.SUNRISE -> sunrise(s)
}
