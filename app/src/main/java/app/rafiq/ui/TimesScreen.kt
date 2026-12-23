package app.rafiq.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.domain.Hijri
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Settings
import java.time.Instant

@Composable
fun TimesScreen(now: Instant, settings: Settings, onSettings: () -> Unit, onGuide: () -> Unit, onInvocations: () -> Unit, onTasbih: () -> Unit, onHajj: () -> Unit) {
    var shift by rememberSaveable { mutableLongStateOf(0L) }
    val date = now.atZone(settings.place.zone).toLocalDate().plusDays(shift)
    val times = remember(date, settings) { PrayerCalculator.day(date, settings) }
    val next = remember(now, settings) { PrayerCalculator.next(now, settings) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                SectionTitle(stringResource(R.string.prayer_times))
                Text(settings.place.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ shift-- }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_day))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    formatDate(date).replaceFirstChar(Char::uppercase),
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                )
                Text(
                    Hijri.of(date, settings.hijriOffset).format(LocalContext.current.resources),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton({ shift++ }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_day))
            }
        }
        Panel {
            if (times == null) {
                Text(stringResource(R.string.not_available), Modifier.padding(18.dp))
            } else {
                times.slots.forEach { slot ->
                    TimeRow(
                        stringResource(slot.prayer.label(date)), formatTime(slot.time, settings.place.zone),
                        main = true, highlighted = slot == next,
                    )
                    if (slot.prayer == Prayer.FAJR) {
                        TimeRow(stringResource(R.string.sunrise), formatTime(times.sunrise, settings.place.zone))
                    }
                }
                PrayerCalculator.lastThirdOfNight(date, settings)?.let {
                    HorizontalDivider(Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                    TimeRow(stringResource(R.string.last_third), formatTime(it, settings.place.zone))
                }
            }
        }
        if (shift != 0L) {
            TextButton({ shift = 0 }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.today_button)) }
        }
        Text(
            stringResource(R.string.calculation_note, stringResource(settings.method.label)),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GuideCard(onGuide)
        InvocationsCard(onInvocations)
        TasbihCard(onTasbih)
        HajjCard(onHajj)
    }
}

@Composable
private fun TimeRow(name: String, time: String, main: Boolean = false, highlighted: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val background = if (highlighted) scheme.primaryContainer else scheme.surfaceContainer
    val color = when {
        highlighted -> scheme.onPrimaryContainer
        main -> scheme.onSurface
        else -> scheme.onSurfaceVariant
    }
    val style = if (main) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(
        Modifier.fillMaxWidth().background(background).heightIn(min = if (main) 54.dp else 40.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), color = color, style = style)
        Text(time, color = color, style = style.copy(fontFeatureSettings = "tnum"))
    }
}
