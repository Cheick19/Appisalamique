package app.rafiq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import app.rafiq.data.Pose

/** Silhouette de profil, tournée vers la droite, dans un carré de 100 unités ; le sol est à y = 94. */
private class Figure(val headX: Float, val headY: Float, val body: List<Float>, val arm: List<Float>)

private val figures = mapOf(
    Pose.STAND to Figure(50f, 15f, listOf(50f, 28f, 50f, 58f, 50f, 91f, 57f, 91f), listOf(50f, 31f, 51f, 45f, 53f, 58f)),
    Pose.RAISE to Figure(50f, 15f, listOf(50f, 28f, 50f, 58f, 50f, 91f, 57f, 91f), listOf(50f, 31f, 59f, 39f, 63f, 22f)),
    Pose.BOW to Figure(83f, 47f, listOf(71f, 47f, 38f, 47f, 38f, 91f, 45f, 91f), listOf(69f, 48f, 55f, 58f, 41f, 68f)),
    Pose.PROSTRATE to Figure(76f, 85f, listOf(65f, 77f, 37f, 60f, 45f, 90f, 20f, 88f, 18f, 92f), listOf(64f, 78f, 60f, 86f, 70f, 92f)),
    Pose.SIT to Figure(41f, 36f, listOf(41f, 49f, 39f, 83f, 68f, 85f, 38f, 91f), listOf(41f, 52f, 47f, 67f, 62f, 79f)),
)

@Composable
fun PoseFigure(pose: Pose, modifier: Modifier = Modifier) {
    val body = MaterialTheme.colorScheme.primary
    val arm = MaterialTheme.colorScheme.tertiary
    val ground = MaterialTheme.colorScheme.outlineVariant
    val figure = figures.getValue(pose)
    Canvas(modifier) {
        val unit = size.minDimension / 100
        val left = (size.width - 100 * unit) / 2
        fun at(x: Float, y: Float) = Offset(left + x * unit, y * unit)
        fun line(points: List<Float>) = Path().apply {
            points.chunked(2).forEachIndexed { i, (x, y) ->
                val p = at(x, y)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        drawLine(ground, at(2f, 96f), at(98f, 96f), 2 * unit, StrokeCap.Round)
        drawPath(line(figure.body), body, style = Stroke(8 * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(line(figure.arm), arm, style = Stroke(4.5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(body, 7.5f * unit, at(figure.headX, figure.headY))
    }
}
