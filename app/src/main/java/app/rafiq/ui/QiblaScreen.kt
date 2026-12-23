package app.rafiq.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.rafiq.R
import app.rafiq.domain.Place
import app.rafiq.domain.PrayerCalculator
import kotlin.math.abs
import kotlin.math.roundToInt

private data class Heading(val degrees: Float, val reliable: Boolean)

/** Écart signé entre deux directions, dans [-180, 180[. */
internal fun angleTo(target: Double, heading: Double): Double = ((target - heading) % 360 + 540) % 360 - 180

private fun compassSensor(manager: SensorManager): Sensor? =
    manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)

/** Cap du haut de l'écran par rapport au nord géographique ; null avant la première mesure. */
@Composable
private fun rememberHeading(place: Place, manager: SensorManager, sensor: Sensor?): Heading? {
    var heading by remember { mutableStateOf<Heading?>(null) }
    val view = LocalView.current
    LifecycleResumeEffect(place, sensor) {
        val declination = GeomagneticField(
            place.latitude.toFloat(), place.longitude.toFloat(), 0f, System.currentTimeMillis(),
        ).declination
        val listener = object : SensorEventListener {
            val raw = FloatArray(9)
            val adjusted = FloatArray(9)
            val angles = FloatArray(3)
            var reliable = true

            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(raw, event.values)
                val (x, y) = when (view.display?.rotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(raw, x, y, adjusted)
                SensorManager.getOrientation(adjusted, angles)
                val measured = Math.toDegrees(angles[0].toDouble()) + declination
                // Lissage léger, en passant toujours par le plus court chemin autour de 360°.
                val last = heading?.degrees?.toDouble() ?: measured
                heading = Heading(((last + angleTo(measured, last) * .2 + 360) % 360).toFloat(), reliable)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                reliable = accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
            }
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { manager.unregisterListener(listener) }
    }
    return heading
}

@Composable
fun QiblaScreen(place: Place) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { compassSensor(manager) }
    val qibla = remember(place) { PrayerCalculator.qibla(place) }
    val heading = rememberHeading(place, manager, sensor)
    val turn = heading?.let { angleTo(qibla, it.degrees.toDouble()) }
    val aligned = turn != null && abs(turn) < 4

    val haptics = LocalHapticFeedback.current
    LaunchedEffect(aligned) { if (aligned) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionTitle(stringResource(R.string.tab_qibla), Modifier.fillMaxWidth())
        Dial(heading?.degrees ?: 0f, qibla.toFloat(), aligned, Modifier.widthIn(max = 380.dp).fillMaxWidth().aspectRatio(1f))
        Text(
            when {
                sensor == null || turn == null -> stringResource(R.string.qibla_bearing, qibla.roundToInt())
                aligned -> stringResource(R.string.qibla_aligned)
                turn > 0 -> stringResource(R.string.qibla_turn_right)
                else -> stringResource(R.string.qibla_turn_left)
            },
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
        )
        if (sensor != null && turn != null) {
            Text(stringResource(R.string.qibla_bearing, qibla.roundToInt()), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (sensor == null) Text(stringResource(R.string.qibla_no_sensor), textAlign = TextAlign.Center)
        if (heading?.reliable == false) {
            Text(stringResource(R.string.qibla_calibrate), color = MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Center)
        }
        Text(
            stringResource(R.string.qibla_place, place.name), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Dial(heading: Float, qibla: Float, aligned: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val cardinals = listOf(R.string.cardinal_n, R.string.cardinal_e, R.string.cardinal_s, R.string.cardinal_w)
        .map { measurer.measure(stringResource(it), MaterialTheme.typography.titleMedium) }
    Canvas(modifier) {
        val r = size.minDimension / 2 - 18.dp.toPx()
        drawCircle(scheme.surfaceContainer, r)
        drawCircle(if (aligned) Saffron else scheme.outlineVariant, r, style = Stroke((if (aligned) 6 else 2).dp.toPx()))
        // Repère fixe : le haut du téléphone.
        drawLine(scheme.onSurface, Offset(center.x, center.y - r - 14.dp.toPx()), Offset(center.x, center.y - r + 8.dp.toPx()), 4.dp.toPx())
        rotate(-heading) {
            for (a in 0 until 360 step 15) rotate(a.toFloat()) {
                val long = a % 90 == 0
                drawLine(
                    scheme.onSurfaceVariant.copy(alpha = if (long) .9f else .35f),
                    Offset(center.x, center.y - r + 12.dp.toPx()),
                    Offset(center.x, center.y - r + (if (long) 24 else 19).dp.toPx()), 2.dp.toPx(),
                )
            }
            cardinals.forEachIndexed { i, label ->
                rotate(i * 90f) {
                    drawText(label, scheme.onSurface, Offset(center.x - label.size.width / 2, center.y - r + 28.dp.toPx()))
                }
            }
            rotate(qibla) {
                val tip = center.y - r + 58.dp.toPx()
                val half = 15.dp.toPx()
                drawPath(
                    Path().apply {
                        moveTo(center.x, tip)
                        lineTo(center.x + half, center.y)
                        lineTo(center.x, center.y - 9.dp.toPx())
                        lineTo(center.x - half, center.y)
                        close()
                    },
                    if (aligned) Saffron else scheme.primary,
                )
                // La Kaaba, au bout de la direction.
                val k = 12.dp.toPx()
                val top = Offset(center.x - k, tip - k * 2.2f)
                drawRect(scheme.onSurface, top, androidx.compose.ui.geometry.Size(k * 2, k * 2))
                drawRect(Saffron, top + Offset(0f, k * .5f), androidx.compose.ui.geometry.Size(k * 2, k * .35f))
            }
        }
    }
}
