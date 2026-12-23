package app.rafiq.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.rafiq.data.asset
import app.rafiq.data.objects
import org.json.JSONObject

/** Un tracé d'un dessin : [tone] est un rôle de couleur, [width] l'épaisseur du trait (null : forme pleine). */
private class Layer(val tone: String, val width: Float?, val path: Path)

/** Dessins du guide (assets/dessins.json), dans un cadre de 160 × 100. Aucun visage n'est représenté. */
private object Drawings {
    private var loaded: Map<String, List<Layer>>? = null

    fun get(context: Context): Map<String, List<Layer>> = loaded ?: run {
        val root = JSONObject(context.asset("dessins.json"))
        root.keys().asSequence().associateWith { name ->
            root.getJSONArray(name).objects().map {
                Layer(
                    it.getString("c"), if (it.has("w")) it.getDouble("w").toFloat() else null,
                    PathParser().parsePathString(it.getString("d")).toPath(),
                )
            }
        }.also { loaded = it }
    }
}

/** [narrow] ne garde que le centre du dessin, pour en aligner plusieurs. */
@Composable
fun Illustration(name: String, modifier: Modifier = Modifier, narrow: Boolean = false) {
    val layers = Drawings.get(LocalContext.current).getValue(name)
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < .5f
    fun color(tone: String) = when (tone) {
        "body" -> scheme.primary
        "accent" -> scheme.tertiary
        "water" -> if (dark) Color(0xFF6FBEF2) else Color(0xFF2F86C9)
        "light" -> scheme.primaryContainer
        "ground" -> scheme.outlineVariant
        else -> error("Couleur inconnue : $tone")
    }
    Canvas(modifier) {
        val frame = if (narrow) 100f else 160f
        val scale = minOf(size.width / frame, size.height / 100f)
        clipRect {
            withTransform({
                translate((size.width - 160 * scale) / 2, (size.height - 100 * scale) / 2)
                scale(scale, scale, Offset.Zero)
            }) {
                layers.forEach {
                    val style = if (it.width == null) Fill else Stroke(it.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawPath(it.path, color(it.tone), style = style)
                }
            }
        }
    }
}

/** Un dessin, ou une suite de positions à enchaîner de gauche à droite. */
@Composable
fun Illustrations(names: List<String>, modifier: Modifier = Modifier) = Row(
    modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
) {
    names.forEachIndexed { i, name ->
        if (i > 0) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Illustration(name, Modifier.weight(1f).fillMaxHeight(), narrow = names.size > 1)
    }
}
