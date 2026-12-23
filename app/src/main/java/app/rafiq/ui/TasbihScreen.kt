package app.rafiq.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Dhikr
import app.rafiq.data.Recitation
import app.rafiq.data.SeriesPlace
import app.rafiq.data.Tasbih
import app.rafiq.data.TasbihStore
import app.rafiq.data.inRound
import java.time.LocalDate

@Composable
fun TasbihCard(onClick: () -> Unit) = EntryCard(
    painterResource(R.drawable.ic_beads), stringResource(R.string.tasbih), stringResource(R.string.tasbih_card), onClick,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasbihScreen(day: LocalDate, onBack: () -> Unit) {
    val context = LocalContext.current
    val content = remember { Tasbih.load(context) }
    val store = remember { TasbihStore(context) }
    val plain = Dhikr.plain(stringResource(R.string.tasbih_plain))
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val dhikr = if (openId == Dhikr.PLAIN) plain else content.groups.flatMap { it.items }.firstOrNull { it.id == openId }
    var vibrate by remember { mutableStateOf(store.vibrate) }
    val back = { if (dhikr != null) openId = null else onBack() }
    BackHandler(onBack = back)

    Scaffold(
        topBar = {
            TopAppBar(
                { Text(dhikr?.title ?: stringResource(R.string.tasbih)) },
                navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        if (dhikr == null) Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.tasbih_intro), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EntryCard(painterResource(R.drawable.ic_beads), plain.title, stringResource(R.string.tasbih_plain_d)) { openId = plain.id }
            content.groups.forEach { group ->
                SectionTitle(group.title, Modifier.padding(start = 4.dp, top = 6.dp))
                Panel {
                    group.items.forEach { d ->
                        val count = store.count(d.id, day)
                        val summary = when {
                            count > 0 -> stringResource(R.string.tasbih_today, count)
                            d.isSeries -> d.steps.filter { it.count > 1 }.joinToString(" + ") { "${it.count}" }
                            d.free -> d.steps[0].text!!.phonetic
                            else -> stringResource(R.string.tasbih_times, d.steps[0].text!!.phonetic, d.steps[0].count)
                        }
                        NavRow(d.title, summary) { openId = d.id }
                    }
                }
            }
            Small(stringResource(R.string.tasbih_fingers), Modifier.padding(horizontal = 4.dp))
            if (!content.reviewed) Notice(stringResource(R.string.tasbih_unreviewed))
        } else Column(Modifier.padding(padding).fillMaxSize()) {
            KeepScreenOn()
            val buzz = { end: Boolean -> if (vibrate) context.buzz(end) }
            val toggle = @Composable {
                FilterChip(vibrate, { vibrate = !vibrate; store.vibrate = vibrate }, { Text(stringResource(R.string.tasbih_vibrate)) })
            }
            if (dhikr.isSeries) Series(dhikr, buzz, toggle) else Single(dhikr, day, store, buzz, toggle)
        }
    }
}

/** Le texte défile en haut ; le bas de l'écran entier compte, pour ne pas avoir à regarder. */
@Composable
private fun Single(dhikr: Dhikr, day: LocalDate, store: TasbihStore, buzz: (Boolean) -> Unit, toggle: @Composable () -> Unit) {
    val step = dhikr.steps[0]
    var count by remember(day) { mutableIntStateOf(store.count(dhikr.id, day)) }
    var target by remember { mutableIntStateOf(if (dhikr.free) store.target(dhikr.id, step.count) else step.count) }
    fun set(value: Int) { count = value; store.setCount(dhikr.id, day, value) }
    val shown = inRound(count, target)
    val rounds = if (target == 0) 0 else count / target
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(if (step.text == null) .5f else 1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            step.text?.let { DhikrText(it) }
            dhikr.merit?.let { Text(it, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium) }
            dhikr.source?.let { Small(it, Modifier.padding(top = 4.dp)) }
            if (dhikr.free && dhikr.merit != null) Small(stringResource(R.string.tasbih_free_note), Modifier.padding(top = 4.dp))
        }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (dhikr.free) listOf(33, 100, 0).forEach { n ->
                FilterChip(target == n, { target = n; store.setTarget(dhikr.id, n) }, { Text(if (n == 0) stringResource(R.string.tasbih_endless) else "$n") })
            }
            toggle()
        }
        CountPad(
            shown, target,
            when {
                rounds > 0 && shown == target && rounds == 1 -> stringResource(R.string.counter_done)
                rounds > 0 -> stringResource(R.string.tasbih_rounds, rounds, count)
                else -> stringResource(R.string.tasbih_tap)
            },
            Modifier.weight(1f),
        ) { set(count + 1); buzz(target > 0 && count % target == 0) }
        Controls(count > 0, { set(count - 1) }, { set(0) })
    }
}

@Composable
private fun Series(dhikr: Dhikr, buzz: (Boolean) -> Unit, toggle: @Composable () -> Unit) {
    val sizes = remember(dhikr.id) { dhikr.steps.map { it.count } }
    var step by rememberSaveable(dhikr.id) { mutableIntStateOf(0) }
    var count by rememberSaveable(dhikr.id) { mutableIntStateOf(0) }
    fun go(place: SeriesPlace) { step = place.step; count = place.count }
    val done = step == sizes.size
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (done) {
                SectionTitle(stringResource(R.string.tasbih_series_done), Modifier.padding(bottom = 8.dp))
                Text(dhikr.merit.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                Small(dhikr.source.orEmpty(), Modifier.padding(top = 4.dp))
            } else {
                Small(stringResource(R.string.guide_step, step + 1, sizes.size))
                DhikrText(dhikr.steps[step].text!!)
                dhikr.steps.getOrNull(step + 1)?.let { Small(stringResource(R.string.step_then, it.text!!.title), Modifier.padding(top = 10.dp)) }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp)) { toggle() }
        val total = sizes.sum()
        CountPad(
            if (done) total else count, if (done) total else sizes[step],
            stringResource(if (done) R.string.counter_done else R.string.tasbih_tap), Modifier.weight(1f), enabled = !done,
        ) {
            val next = SeriesPlace(step, count).add(sizes)
            val changed = next.step != step
            go(next)
            buzz(changed)
        }
        Controls(done || step > 0 || count > 0, { go(SeriesPlace(step, count).minus(sizes)) }, { go(SeriesPlace()) })
    }
}

@Composable
private fun DhikrText(text: Recitation) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(text.arabic, Modifier.fillMaxWidth(), style = arabic, textAlign = TextAlign.Center)
    Text(
        text.phonetic, Modifier.padding(top = 4.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
    )
    Text(text.meaning, Modifier.padding(top = 4.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun CountPad(count: Int, target: Int, hint: String, modifier: Modifier, enabled: Boolean = true, onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val unit = stringResource(R.string.tasbih)
    val description = if (target == 0) stringResource(R.string.tasbih_pad_endless, count) else stringResource(R.string.counter_description, unit, count, target)
    Box(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(28.dp)).background(scheme.surfaceContainer)
            .clickable(enabled = enabled, role = Role.Button, onClick = onAdd)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                liveRegion = LiveRegionMode.Polite
                if (enabled) onClick { onAdd(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.padding(16.dp).size(228.dp)) {
            val width = 12.dp.toPx()
            val side = size.minDimension - width
            val corner = Offset((size.width - side) / 2, (size.height - side) / 2)
            val stroke = Stroke(width, cap = StrokeCap.Round)
            drawArc(scheme.outlineVariant, 0f, 360f, false, corner, Size(side, side), style = stroke)
            if (target > 0 && count > 0) drawArc(scheme.primary, -90f, 360f * count / target, false, corner, Size(side, side), style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count", style = MaterialTheme.typography.displayLarge)
            if (target > 0) Text(stringResource(R.string.tasbih_of, target), style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
            Text(hint, Modifier.padding(top = 4.dp).size(width = 170.dp, height = 40.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Controls(enabled: Boolean, onMinus: () -> Unit, onReset: () -> Unit) =
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp), Arrangement.SpaceBetween) {
        TextButton(onMinus, enabled = enabled) { Text(stringResource(R.string.counter_minus)) }
        TextButton(onReset, enabled = enabled) { Text(stringResource(R.string.counter_reset)) }
    }

/** Une vibration brève par zikr, deux longues à la fin : on sait où l'on en est sans regarder. */
private fun Context.buzz(end: Boolean) {
    val effect = if (end) VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 260), -1)
    else VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE)
    getSystemService(Vibrator::class.java)?.vibrate(effect)
}
