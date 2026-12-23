package app.rafiq.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.PrayerStatus
import app.rafiq.domain.DayTimes
import app.rafiq.domain.Prayer
import app.rafiq.domain.Settings
import java.time.Instant
import java.time.LocalDate

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer,
) { Column(Modifier.padding(vertical = 6.dp), content = content) }

/** Pastille d'état : la forme et l'icône changent autant que la couleur. */
@Composable
fun StatusDot(status: PrayerStatus?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val done = status == PrayerStatus.ON_TIME || status == PrayerStatus.CONGREGATION
    val fill = when (status) {
        PrayerStatus.ON_TIME, PrayerStatus.CONGREGATION -> scheme.primary
        PrayerStatus.LATE, PrayerStatus.MADE_UP -> scheme.primaryContainer
        else -> Color.Transparent
    }
    val stroke = when {
        status == PrayerStatus.MISSED -> scheme.tertiary
        status == null || status == PrayerStatus.EXCUSED -> scheme.onSurfaceVariant.copy(alpha = .45f)
        else -> fill
    }
    Box(
        modifier.size(30.dp).background(fill, CircleShape).border(2.dp, stroke, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when (status) {
            null -> Unit
            PrayerStatus.MISSED -> Icon(Icons.Default.Refresh, null, Modifier.size(18.dp), tint = scheme.tertiary)
            PrayerStatus.EXCUSED -> Text("–", color = scheme.onSurfaceVariant)
            else -> Icon(
                Icons.Default.Check, null, Modifier.size(18.dp),
                tint = if (done) scheme.onPrimary else scheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    hint: @Composable (T) -> String? = { null },
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .selectable(option == selected, role = Role.RadioButton) { onPick(option) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(option == selected, onClick = null)
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(label(option), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        hint(option)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
    dismissButton = extra,
)

/** Les cinq prières d'une journée, à toucher pour noter leur état. */
@Composable
fun PrayerLogPanel(
    now: Instant,
    times: DayTimes?,
    date: LocalDate,
    settings: Settings,
    logs: Logs,
    onOpen: (Prayer) -> Unit,
) = Panel {
    Prayer.entries.forEach { prayer ->
        val status = logs[date.toEpochDay() to prayer]
        val time = times?.prayers?.get(prayer)
        val reached = time == null || time <= now
        val alpha = if (reached) 1f else .55f
        Row(
            Modifier.fillMaxWidth().clickable(enabled = reached) { onOpen(prayer) }
                .heightIn(min = 56.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StatusDot(status)
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(prayer.label(date)), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                )
                Text(
                    stringResource(status?.label ?: if (reached) R.string.not_logged else R.string.not_yet),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (time != null) Text(
                formatTime(time, settings.place.zone), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            )
        }
    }
}

@Composable
fun StatusDialog(
    prayer: Prayer,
    date: LocalDate,
    current: PrayerStatus?,
    onStatus: (LocalDate, Prayer, PrayerStatus?) -> Unit,
    onDismiss: () -> Unit,
) = ChoiceDialog(
    title = "${stringResource(prayer.label(date))} · ${formatDate(date)}",
    options = PrayerStatus.entries,
    selected = current,
    label = { stringResource(it.label) },
    hint = { if (it == PrayerStatus.EXCUSED) stringResource(R.string.status_excused_hint) else null },
    onPick = { onStatus(date, prayer, it); onDismiss() },
    onDismiss = onDismiss,
    extra = if (current == null) null else ({
        TextButton({ onStatus(date, prayer, null); onDismiss() }) { Text(stringResource(R.string.status_clear)) }
    }),
)
