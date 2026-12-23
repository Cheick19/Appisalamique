package app.rafiq.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.PrayerStatus
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TrackingScreen(
    now: Instant,
    day: LocalDate,
    settings: Settings,
    logs: Logs,
    remaining: Map<Prayer, Remaining>,
    onStatus: (LocalDate, Prayer, PrayerStatus?) -> Unit,
    onMadeUp: (Prayer) -> Unit,
    onSetRemaining: (Prayer, Int) -> Unit,
    onWeek: () -> Unit,
    onRamadan: () -> Unit,
) {
    var daysAgo by rememberSaveable { mutableIntStateOf(0) }
    val date = day.minusDays(daysAgo.toLong())
    val times = remember(date, settings) { PrayerCalculator.day(date, settings) }
    var editing by remember { mutableStateOf<Prayer?>(null) }
    var counting by remember { mutableStateOf<Prayer?>(null) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionTitle(stringResource(R.string.my_prayers), Modifier.padding(start = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (ago in 6 downTo 0) {
                DayCell(day.minusDays(ago.toLong()), logs, ago == daysAgo, Modifier.weight(1f)) { daysAgo = ago }
            }
        }
        PrayerLogPanel(now, times, date, settings, logs) { editing = it }

        EntryCard(
            rememberVectorPainter(Icons.Default.DateRange), stringResource(R.string.act_week), stringResource(R.string.week_card), onWeek,
        )
        MonthPanel(day, logs)

        SectionTitle(stringResource(R.string.to_make_up), Modifier.padding(start = 4.dp, top = 10.dp))
        Panel {
            Prayer.entries.forEach { prayer ->
                val count = remaining[prayer]?.total ?: 0
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(prayer.label()), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton({ counting = prayer }) { Text("$count", style = MaterialTheme.typography.titleLarge) }
                    TextButton({ onMadeUp(prayer) }, enabled = count > 0) { Text(stringResource(R.string.made_up_one)) }
                }
            }
        }
        Text(
            stringResource(R.string.to_make_up_hint), Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EntryCard(
            painterResource(R.drawable.ic_moon), stringResource(R.string.ramadan_title), stringResource(R.string.ramadan_summary), onRamadan,
        )
    }

    editing?.let { p -> StatusDialog(p, date, logs[date.toEpochDay() to p], onStatus) { editing = null } }
    counting?.let { p ->
        CountDialog(stringResource(R.string.edit_remaining, stringResource(p.label())), remaining[p] ?: Remaining(0, 0), { onSetRemaining(p, it); counting = null }) { counting = null }
    }
}

private val PrayerStatus?.isPrayed
    get() = this != null && this != PrayerStatus.MISSED && this != PrayerStatus.EXCUSED

@Composable
private fun DayCell(date: LocalDate, logs: Logs, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val prayed = Prayer.entries.count { logs[date.toEpochDay() to it].isPrayed }
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRENCH),
            style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
        )
        Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleMedium)
        Text("$prayed/5", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthPanel(day: LocalDate, logs: Logs) {
    val first = day.minusDays(29).toEpochDay()
    // Les prières dispensées ne comptent ni pour ni contre.
    val noted = logs.filter { (key, status) -> key.first in first..day.toEpochDay() && status != PrayerStatus.EXCUSED }.values
    val prayed = noted.count { it.isPrayed }
    Panel {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.last_30_days), style = MaterialTheme.typography.titleMedium)
            if (noted.isEmpty()) {
                Text(stringResource(R.string.last_30_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LinearProgressIndicator({ prayed / noted.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                Text(stringResource(R.string.last_30_summary, prayed, noted.size))
            }
        }
    }
}

@Composable
fun CountDialog(title: String, current: Remaining, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current.total.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value >= current.fromJournal
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { new -> text = new.filter(Char::isDigit).take(6) },
                singleLine = true,
                isError = !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = if (current.fromJournal > 0) {
                    { Text(stringResource(R.string.edit_remaining_min, current.fromJournal)) }
                } else null,
            )
        },
        confirmButton = { TextButton({ value?.let(onSave) }, enabled = valid) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
