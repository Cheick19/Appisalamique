package app.rafiq.ui

import android.app.Activity
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.SoundEffectConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.rafiq.R
import app.rafiq.data.Dhikr
import app.rafiq.data.DhikrStep
import app.rafiq.data.SeriesPlace
import app.rafiq.data.TasbihStore
import app.rafiq.data.beads
import app.rafiq.data.inRound
import java.time.LocalDate

/** Ce que l'on voit à un moment : [key] change à chaque étape ou nouveau tour, et le paysage avec lui. */
private data class Frame(val key: Int, val step: DhikrStep, val count: Int, val size: Int, val label: String? = null)

/** Tout l'écran compte : on touche n'importe où, sans avoir à regarder. */
@Composable
fun TasbihCounter(dhikr: Dhikr, day: LocalDate, store: TasbihStore, onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    var options by rememberSaveable { mutableStateOf(false) }
    var vibrate by remember { mutableStateOf(store.vibrate) }
    KeepScreenOn()

    val sizes = remember(dhikr) { dhikr.steps.map { it.count } }
    val saved = remember(dhikr, day) { if (dhikr.daily) store.place(dhikr.id, day).takeIf { it.step < sizes.size } else null } ?: SeriesPlace()
    var step by rememberSaveable(dhikr.id) { mutableIntStateOf(saved.step) }
    var inStep by rememberSaveable(dhikr.id) { mutableIntStateOf(saved.count) }
    var count by remember(day) { mutableIntStateOf(store.count(dhikr.id, day)) }
    var target by remember { mutableIntStateOf(if (dhikr.free) store.target(dhikr.id, sizes[0]) else sizes[0]) }
    fun go(place: SeriesPlace) { step = place.step; inStep = place.count; if (dhikr.daily) store.setPlace(dhikr.id, day, place) }
    fun set(value: Int) { count = value; store.setCount(dhikr.id, day, value) }

    val done = dhikr.isSeries && step >= sizes.size
    // Un tour sans fin fait quand même avancer les perles et le paysage, 33 par 33.
    val round = if (target == 0) 33 else target
    val frame = if (dhikr.isSeries) step.coerceAtMost(sizes.lastIndex).let { i ->
        Frame(i, dhikr.steps[i], if (done) sizes[i] else inStep, sizes[i], stringResource(R.string.guide_step, i + 1, sizes.size))
    } else Frame(if (count == 0) 0 else (count - 1) / round, dhikr.steps[0], inRound(count, round), round)

    val add by rememberUpdatedState {
        if (!done) {
            view.playSoundEffect(SoundEffectConstants.CLICK)
            val end = if (dhikr.isSeries) SeriesPlace(step, inStep).add(sizes).let { next -> (next.step != step).also { go(next) } }
            else { set(count + 1); target > 0 && count % target == 0 }
            if (if (dhikr.isSeries) step >= sizes.size else count % round == 0) onDone()
            if (vibrate) context.buzz(end)
        }
    }

    val dark = isSystemInDarkTheme()
    val first = remember(dhikr.id) { Math.floorMod(dhikr.id.hashCode(), SCENES) }
    fun sceneOf(key: Int) = (first + key) % SCENES
    StatusBarIcons(light = dark || isNightScene(sceneOf(frame.key)), after = dark)
    val grain = remember { paperGrain() }
    val paper = Paper(dark)

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { add() } }) {
        // À la fin d'une étape, le paysage terminé s'efface doucement devant le suivant.
        Crossfade(frame.key, animationSpec = tween(900), label = "paysage") { key ->
            val shown = when {
                key == frame.key -> frame
                else -> (if (dhikr.isSeries) dhikr.steps[key.coerceAtMost(sizes.lastIndex)] else frame.step).let { s ->
                    val size = if (dhikr.isSeries) s.count else round
                    Frame(key, s, if (key < frame.key) size else 0, size, if (dhikr.isSeries) stringResource(R.string.guide_step, key + 1, sizes.size) else null)
                }
            }
            val moving = remember { Animatable((shown.count - 1).coerceAtLeast(0).toFloat()) }
            LaunchedEffect(shown.count) { moving.animateTo(shown.count.toFloat(), tween(420)) }
            Canvas(Modifier.fillMaxSize()) { scene(sceneOf(key), moving.value / shown.size, dark, grain) }
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val limit = maxHeight * .54f
                    Column(Modifier.fillMaxSize()) {
                        DhikrPaper(shown, dhikr, paper, Modifier.padding(start = 16.dp, end = 16.dp, top = 56.dp).heightIn(max = limit))
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                            val radius = min(maxWidth * .34f, (maxHeight - 34.dp) * .42f)
                            val onString = beads(shown.size)
                            Canvas(Modifier.fillMaxSize()) {
                                val passed = moving.value.let { v ->
                                    // Au-delà d'un passage, les perles repartent de la gauche.
                                    val turns = kotlin.math.ceil(v / onString).toInt() - 1
                                    if (v <= 0) 0f else v - turns.coerceAtLeast(0) * onString
                                }
                                misbaha(onString, passed, Offset(size.width / 2, size.height / 2 - 12.dp.toPx()), radius.toPx())
                            }
                            Surface(
                                Modifier.padding(bottom = 24.dp).size(min(radius * 1.16f, 132.dp)), CircleShape,
                                paper.back, paper.ink, shadowElevation = 6.dp, border = BorderStroke(1.dp, paper.line),
                            ) {
                                Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                                    val endless = !dhikr.isSeries && target == 0
                                    Text("${if (endless) count else shown.count}", style = MaterialTheme.typography.displayMedium)
                                    if (!endless) Text(stringResource(R.string.tasbih_of, shown.size), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.size(84.dp))
            }
        }

        val unit = dhikr.title
        val description = if (!dhikr.isSeries && target == 0) stringResource(R.string.tasbih_pad_endless, unit, count)
        else stringResource(R.string.counter_description, unit, frame.count, frame.size)
        // Pour les lecteurs d'écran : un seul bouton, au centre.
        Box(Modifier.align(Alignment.Center).padding(top = 130.dp).size(170.dp).clearAndSetSemantics {
            contentDescription = description
            role = Role.Button
            liveRegion = LiveRegionMode.Polite
            if (!done) onClick { add(); true }
        })

        Row(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = paper.back, contentColor = paper.ink) {
                IconButton(onBack, Modifier.size(42.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            }
            Surface(Modifier.padding(start = 8.dp), CircleShape, paper.back, paper.ink) {
                Text(dhikr.title, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val rounds = if (dhikr.isSeries || target == 0) 0 else count / target
            val hint = when {
                done -> stringResource(R.string.tasbih_series_done)
                rounds > 0 && count > target -> stringResource(R.string.tasbih_rounds, rounds, count)
                rounds == 1 -> stringResource(R.string.counter_done)
                (if (dhikr.isSeries) step + inStep else count) == 0 -> stringResource(R.string.tasbih_tap)
                else -> null
            }
            if (hint != null) Surface(Modifier.padding(bottom = 8.dp), CircleShape, paper.back.copy(alpha = .92f), paper.ink) {
                Text(hint, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
            }
            Surface(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp), paper.back, paper.ink) {
                Row(Modifier.padding(horizontal = 4.dp), Arrangement.SpaceBetween) {
                    val can = if (dhikr.isSeries) step > 0 || inStep > 0 else count > 0
                    TextButton({ if (dhikr.isSeries) go(SeriesPlace(step, inStep).minus(sizes)) else set(count - 1) }, enabled = can) {
                        val label = stringResource(R.string.counter_minus)
                        Text("−1", Modifier.semantics { contentDescription = label })
                    }
                    TextButton({ options = true }) { Text(stringResource(if (dhikr.merit == null) R.string.tasbih_options_plain else R.string.tasbih_options)) }
                    TextButton({ if (dhikr.isSeries) go(SeriesPlace()) else set(0) }, enabled = can) { Text(stringResource(R.string.counter_restart), maxLines = 1) }
                }
            }
        }
    }

    if (options) Options(dhikr, target, vibrate, { target = it; store.setTarget(dhikr.id, it) }, { vibrate = it; store.vibrate = it }) { options = false }
}

/** Couleurs de papier, claires le jour et sombres la nuit. */
private class Paper(dark: Boolean) {
    val back = if (dark) Color(0xFF1C2342) else Color(0xFFFCF5E6)
    val ink = if (dark) Color(0xFFE9EAF5) else Color(0xFF2C2417)
    val line = if (dark) Color(0xFF7C6A3E) else Color(0xFFD9B77E)
}

@Composable
private fun DhikrPaper(frame: Frame, dhikr: Dhikr, paper: Paper, modifier: Modifier) {
    val text = frame.step.text
    if (text == null && frame.label == null) return
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(14.dp), paper.back, paper.ink, shadowElevation = 6.dp) {
        Surface(Modifier.padding(6.dp), RoundedCornerShape(10.dp), Color.Transparent, paper.ink, border = BorderStroke(1.dp, paper.line)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                frame.label?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                if (text == null) Text(frame.step.title, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                else {
                    Text(text.arabic, Modifier.fillMaxWidth(), style = if (text.arabic.length > 160) arabic.copy(fontSize = 20.sp, lineHeight = 40.sp) else arabic, textAlign = TextAlign.Center)
                    Text(text.phonetic, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    if (!text.isQuran) SpeakIcon(text)
                    Text(text.meaning, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), textAlign = TextAlign.Center)
                    Text(if (dhikr.isSeries) text.source else dhikr.source ?: text.source, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Options(dhikr: Dhikr, target: Int, vibrate: Boolean, onTarget: (Int) -> Unit, onVibrate: (Boolean) -> Unit, onClose: () -> Unit) = AlertDialog(
    onClose,
    confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
    title = { Text(dhikr.title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            dhikr.merit?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            dhikr.source?.let { Small(it) }
            if (dhikr.free) {
                Text(stringResource(R.string.tasbih_how_many), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 10, 33, 100, 0).forEach { n ->
                        FilterChip(target == n, { onTarget(n) }, { Text(if (n == 0) stringResource(R.string.tasbih_endless) else "$n") })
                    }
                }
                if (dhikr.merit != null) Small(stringResource(R.string.tasbih_free_note))
            }
            FilterChip(vibrate, { onVibrate(!vibrate) }, { Text(stringResource(R.string.tasbih_vibrate)) })
        }
    },
)

/** Icônes de la barre d'état lisibles sur le paysage, puis remises comme avant. */
@Composable
private fun StatusBarIcons(light: Boolean, after: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    val bars = remember(window) { WindowCompat.getInsetsController(window, view) }
    LaunchedEffect(light) { bars.isAppearanceLightStatusBars = !light }
    DisposableEffect(Unit) { onDispose { bars.isAppearanceLightStatusBars = !after } }
}

/** Une vibration brève par zikr, deux longues à la fin : on sait où l'on en est sans regarder. */
private fun Context.buzz(end: Boolean) {
    val effect = if (end) VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 260), -1)
    else VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE)
    getSystemService(Vibrator::class.java)?.vibrate(effect)
}
