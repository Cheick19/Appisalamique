package app.rafiq.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import app.rafiq.data.MoodSky

/** Le temps qu'il fait dans le cœur : un ciel et une colline. Ni visage, ni personne. */
fun DrawScope.moodSky(sky: MoodSky) {
    fun back(top: Long, bottom: Long) = drawRect(Brush.verticalGradient(listOf(Color(top), Color(bottom))))
    fun ground(color: Long, y: Float = .78f) = hill(y + .03f, y - .03f, y + .02f, Color(color), 1f)
    val u = minOf(w, h)
    val white = Color.White
    fun drops(count: Int, length: Float, alpha: Float) = repeat(count) { i ->
        val x = w * (.2f + .62f * ((i * 37) % 100) / 100f); val y = h * (.5f + .24f * ((i * 53) % 100) / 100f)
        drawLine(Color(0xFFDDEBFF), Offset(x, y), Offset(x - u * length * .3f, y + u * length), u * .018f, StrokeCap.Round, alpha = alpha)
    }
    when (sky) {
        MoodSky.SUN -> {
            back(0xFF7DBBE6, 0xFFF7E8BE); halo(Offset(w * .5f, h * .42f), u * .15f, Color(0xFFFFE08A)); ground(0xFF8DB45F)
            dots(4, 12, .05f, .84f, .95f, .96f, u * .03f, listOf(Color(0xFFF2B33D), Color(0xFFFFF2D8), Color(0xFFE5704B)), 1f)
        }
        MoodSky.RAIN -> {
            back(0xFF4E6484, 0xFF9DB1C6); drops(16, .11f, .8f)
            cloud(w * .5f, h * .36f, u * .2f, Color(0xFFE3EAF2), 1f); ground(0xFF5E7F6B)
        }
        MoodSky.DRIZZLE -> {
            back(0xFF7FA3B8, 0xFFE3E4D4); halo(Offset(w * .66f, h * .32f), u * .1f, Color(0xFFFFF3CF)); drops(9, .05f, .9f)
            cloud(w * .44f, h * .38f, u * .16f, white, 1f); ground(0xFF7FA57C)
        }
        MoodSky.WIND -> {
            back(0xFF6F93AE, 0xFFDCD9C4); cloud(w * .7f, h * .26f, u * .11f, white, 1f)
            for ((y, from, to) in listOf(Triple(.38f, .1f, .62f), Triple(.5f, .28f, .88f), Triple(.62f, .08f, .52f))) drawPath(Path().apply {
                moveTo(w * from, h * y); lineTo(w * to, h * y)
                cubicTo(w * to + u * .16f, h * y, w * to + u * .13f, h * y - u * .16f, w * to, h * y - u * .11f)
            }, white, alpha = .9f, style = Stroke(u * .028f, cap = StrokeCap.Round))
            ground(0xFFB59B68)
        }
        MoodSky.STORM -> {
            back(0xFF2B2745, 0xFF8A5560)
            drawPath(Path().apply {
                moveTo(w * .53f, h * .38f); lineTo(w * .53f - u * .13f, h * .38f + u * .24f); lineTo(w * .53f - u * .02f, h * .38f + u * .24f)
                lineTo(w * .53f - u * .09f, h * .38f + u * .44f); lineTo(w * .53f + u * .13f, h * .38f + u * .17f); lineTo(w * .53f + u * .02f, h * .38f + u * .17f); close()
            }, Color(0xFFFFD15C))
            cloud(w * .5f, h * .34f, u * .2f, Color(0xFFB9AFC4), 1f); ground(0xFF4B4152, .84f)
        }
        MoodSky.LONELY -> {
            back(0xFF141B45, 0xFF5B5C96); halo(Offset(w * .3f, h * .28f), u * .035f, Color(0xFFFFF3CF)); ground(0xFF39406B, .74f)
            drawLine(Color(0xFF1C2147), Offset(w * .66f, h * .75f), Offset(w * .66f, h * .56f), u * .035f, StrokeCap.Round)
            drawCircle(Color(0xFF262C5C), u * .13f, Offset(w * .66f, h * .5f))
        }
        MoodSky.STARS -> {
            back(0xFF0B1238, 0xFF4A4E88)
            dots(21, 34, .04f, .06f, .96f, .66f, u * .012f, listOf(Color(0xFFFFF6DD), Color(0xFFDCE3FF)), 1f)
            halo(Offset(w * .68f, h * .26f), u * .04f, Color(0xFFFFF6DD)); ground(0xFF2B3160)
        }
        MoodSky.FOG -> {
            back(0xFFB9BECB, 0xFFF3D9BC); halo(Offset(w * .5f, h * .5f), u * .13f, Color(0xFFFFEFC9)); ground(0xFF8E9A82, .7f)
            for ((y, a) in listOf(.56f to .5f, .68f to .7f, .8f to .85f)) drawOval(white, Offset(-w * .1f, h * y), Size(w * 1.2f, h * .13f), alpha = a * .7f)
        }
        MoodSky.DUSK -> {
            back(0xFF5D4B78, 0xFFF0A36B); halo(Offset(w * .5f, h * .74f), u * .13f, Color(0xFFFFD79A)); ground(0xFF6B4A55, .76f)
        }
        MoodSky.DRY -> {
            back(0xFFE9B779, 0xFFFBE7C0); halo(Offset(w * .72f, h * .28f), u * .1f, Color(0xFFFFF7E0)); ground(0xFFD09A5C, .7f)
            val twig = Color(0xFF7A5238); val x = w * .34f; val y = h * .74f
            drawLine(twig, Offset(x, y), Offset(x, y - u * .3f), u * .03f, StrokeCap.Round)
            for ((dx, from, to) in listOf(Triple(-.13f, .14f, .3f), Triple(.13f, .18f, .34f))) drawLine(twig, Offset(x, y - u * from), Offset(x + u * dx, y - u * to), u * .022f, StrokeCap.Round)
            drawCircle(Color(0xFF7D9A4B), u * .035f, Offset(x + u * .14f, y - u * .36f))
        }
        MoodSky.FAR -> {
            back(0xFF2F4270, 0xFFE8B48F); halo(Offset(w * .56f, h * .56f), u * .05f, Color(0xFFFFF1C2)); ground(0xFF55627F, .64f)
            drawPath(Path().apply {
                moveTo(w * .28f, h); cubicTo(w * .75f, h * .86f, w * .3f, h * .78f, w * .55f, h * .63f)
                lineTo(w * .57f, h * .63f); cubicTo(w * .4f, h * .78f, w * .98f, h * .86f, w * .56f, h); close()
            }, Color(0xFFF3DDB8))
        }
        MoodSky.CLOUD -> {
            back(0xFF7FA9CC, 0xFFE5EAE0); halo(Offset(w * .6f, h * .34f), u * .13f, Color(0xFFFFE9A8))
            cloud(w * .44f, h * .44f, u * .19f, Color(0xFFF4F6FA), 1f); ground(0xFF88A574)
        }
    }
}
