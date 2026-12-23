package app.rafiq.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.rafiq.R
import app.rafiq.data.Counter

/** Compteur de tours, de trajets ou de cailloux. Il reste enregistré : la foule et la fatigue font oublier. */
@Composable
fun CounterBlock(counter: Counter) {
    val saved = LocalContext.current.let { remember { it.getSharedPreferences("compteurs", Context.MODE_PRIVATE) } }
    var count by remember(counter.id) { mutableIntStateOf(saved.getInt(counter.id, 0).coerceIn(0, counter.total)) }
    val haptic = LocalHapticFeedback.current
    fun set(value: Int) { count = value; saved.edit { putInt(counter.id, value) } }
    fun add() {
        if (count == counter.total) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        set(count + 1)
    }

    val done = count == counter.total
    val scheme = MaterialTheme.colorScheme
    val ink = if (done) scheme.onPrimary else scheme.onPrimaryContainer
    val description = stringResource(R.string.counter_description, counter.unit, count, counter.total)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.size(168.dp).clip(CircleShape).background(if (done) scheme.primary else scheme.primaryContainer)
                .clickable(enabled = !done, role = Role.Button, onClick = ::add)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    liveRegion = LiveRegionMode.Polite
                    if (!done) onClick { add(); true }
                },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text(counter.unit, color = ink, style = MaterialTheme.typography.titleMedium)
            Text("$count / ${counter.total}", color = ink, style = MaterialTheme.typography.displaySmall)
        }
        val hint = when {
            done -> stringResource(R.string.counter_done)
            counter.hints.isNotEmpty() -> counter.hints[count % counter.hints.size]
            else -> null
        }
        hint?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Row {
            TextButton({ set(count - 1) }, enabled = count > 0) { Text(stringResource(R.string.counter_minus)) }
            TextButton({ set(0) }, enabled = count > 0) { Text(stringResource(R.string.counter_reset)) }
        }
    }
}
