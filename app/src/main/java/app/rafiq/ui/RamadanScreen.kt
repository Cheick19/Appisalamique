package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.FastStatus
import app.rafiq.data.recitations
import app.rafiq.domain.FastTimes
import app.rafiq.domain.Ramadan
import app.rafiq.domain.School
import app.rafiq.domain.Settings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

typealias Fasts = Map<Long, FastStatus>

private enum class Sub { TIMES, ZAKAT }

/** Carte affichée pendant le Ramadan et les deux mois qui le précèdent. */
@Composable
fun RamadanCard(now: Instant, settings: Settings, toMakeUp: Int, onClick: () -> Unit) {
    val today = now.atZone(settings.place.zone).toLocalDate()
    val ramadan = remember(today, settings.hijriOffset) { Ramadan.currentOrNext(today, settings.hijriOffset) }
    val wait = (ramadan.start.toEpochDay() - today.toEpochDay()).toInt()
    if (wait > 60) return
    val times = remember(now, settings) { FastTimes.next(now, settings) }
    EntryCard(
        painterResource(R.drawable.ic_moon),
        if (today in ramadan) stringResource(R.string.ramadan_day, ramadan.dayNumber(today)) else countdown(wait),
        when {
            times != null -> stringResource(
                R.string.ramadan_card_times, formatTime(times.suhurEnd, settings.place.zone), formatTime(times.iftar, settings.place.zone),
            )
            toMakeUp > 0 -> pluralStringResource(R.plurals.days_to_make_up, toMakeUp, toMakeUp)
            else -> stringResource(R.string.ramadan_card_prepare)
        },
        onClick,
    )
}

@Composable
private fun countdown(days: Int) = pluralStringResource(R.plurals.ramadan_in, days, days)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RamadanScreen(
    now: Instant, settings: Settings, fasts: Fasts, toMakeUp: Remaining,
    onFast: (LocalDate, FastStatus?) -> Unit, onMadeUp: () -> Unit, onSetRemaining: (Int) -> Unit,
    onSettings: () -> Unit, onBack: () -> Unit, readingPlan: @Composable () -> Unit,
) {
    var sub by rememberSaveable { mutableStateOf<Sub?>(null) }
    val back = { if (sub != null) sub = null else onBack() }
    BackHandler(onBack = back)
    val today = now.atZone(settings.place.zone).toLocalDate()
    val coming = remember(today, settings.hijriOffset) { Ramadan.currentOrNext(today, settings.hijriOffset) }
    val scroll = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            when (sub) { Sub.TIMES -> R.string.ramadan_times; Sub.ZAKAT -> R.string.zakat_title; null -> R.string.ramadan_title },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        when (sub) {
            Sub.TIMES -> MonthTimes(coming, today, settings, Modifier.padding(padding))
            Sub.ZAKAT -> ZakatForm(Modifier.padding(padding))
            null -> Column(
                Modifier.padding(padding).verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TodayFast(now, today, coming, settings)
                Panel {
                    NavRow(stringResource(R.string.ramadan_times), stringResource(R.string.ramadan_times_d)) { sub = Sub.TIMES }
                    NavRow(stringResource(R.string.zakat_title), stringResource(R.string.zakat_summary)) { sub = Sub.ZAKAT }
                    NavRow(stringResource(R.string.hijri_adjust), stringResource(R.string.hijri_adjust_d), onClick = onSettings)
                }
                FastLogSection(today, settings, fasts, onFast)
                MakeUpSection(toMakeUp, settings.school, onMadeUp, onSetRemaining)
                SectionTitle(stringResource(R.string.tab_quran), Modifier.padding(start = 4.dp, top = 10.dp))
                readingPlan()
                Notice(stringResource(R.string.ramadan_unreviewed))
            }
        }
    }
}

@Composable
private fun TodayFast(now: Instant, today: LocalDate, ramadan: Ramadan, settings: Settings) {
    val context = LocalContext.current
    val iftar = remember { context.recitations().getValue("iftar") }
    val times = remember(now, settings) { FastTimes.next(now, settings) }
    val zone = settings.place.zone
    Panel {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(
                if (today in ramadan) stringResource(R.string.ramadan_day, ramadan.dayNumber(today))
                else countdown((ramadan.start.toEpochDay() - today.toEpochDay()).toInt()),
            )
            if (times == null) {
                if (today !in ramadan) Text(stringResource(R.string.ramadan_expected, formatDate(ramadan.start)))
                Text(stringResource(R.string.ramadan_moon), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row {
                    BigTime(stringResource(R.string.suhur_until), formatTime(times.suhurEnd, zone), Modifier.weight(1f))
                    BigTime(stringResource(R.string.iftar), formatTime(times.iftar, zone), Modifier.weight(1f))
                }
                val fasting = now >= times.suhurEnd
                Text(
                    stringResource(
                        if (fasting) R.string.iftar_in else R.string.suhur_in,
                        formatDuration(Duration.between(now, if (fasting) times.iftar else times.suhurEnd)),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Small(stringResource(R.string.ramadan_tips))
            }
        }
    }
    if (times != null) RecitationBlock(iftar)
}

@Composable
private fun BigTime(label: String, time: String, modifier: Modifier) = Column(modifier) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(time, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun FastLogSection(today: LocalDate, settings: Settings, fasts: Fasts, onFast: (LocalDate, FastStatus?) -> Unit) {
    val month = remember(today, settings.hijriOffset) { Ramadan.currentOrLast(today, settings.hijriOffset) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    SectionTitle(stringResource(R.string.my_fasts), Modifier.padding(start = 4.dp, top = 10.dp))
    Panel {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(if (today in month) R.string.ramadan_year else R.string.ramadan_last, month.year),
                Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.titleMedium,
            )
            month.days.chunked(6).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { d ->
                        FastCell(month.dayNumber(d), d, fasts[d.toEpochDay()], d <= today, Modifier.weight(1f)) { editing = d }
                    }
                    repeat(6 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text(
                stringResource(R.string.fasts_summary, month.days.count { fasts[it.toEpochDay()] == FastStatus.FASTED }),
                Modifier.padding(horizontal = 6.dp),
            )
            Small(stringResource(R.string.fasts_hint), Modifier.padding(horizontal = 6.dp))
        }
    }
    editing?.let { d ->
        val current = fasts[d.toEpochDay()]
        ChoiceDialog(
            title = formatDate(d), options = FastStatus.entries, selected = current,
            label = { stringResource(it.label) },
            hint = {
                when (it) {
                    FastStatus.TO_MAKE_UP -> stringResource(R.string.fast_missed_hint)
                    FastStatus.FED -> stringResource(R.string.fast_fed_hint)
                    else -> null
                }
            },
            onPick = { onFast(d, it); editing = null },
            onDismiss = { editing = null },
            extra = if (current == null) null else ({
                TextButton({ onFast(d, null); editing = null }) { Text(stringResource(R.string.status_clear)) }
            }),
        )
    }
}

/** Une case du mois : l'icône change autant que la couleur. */
@Composable
private fun FastCell(number: Int, date: LocalDate, status: FastStatus?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (fill, ink) = when (status) {
        FastStatus.FASTED -> scheme.primary to scheme.onPrimary
        FastStatus.MADE_UP, FastStatus.FED -> scheme.primaryContainer to scheme.onPrimaryContainer
        else -> Color.Transparent to scheme.onSurface
    }
    val shape = RoundedCornerShape(12.dp)
    val description = "${formatDate(date)}, ${stringResource(status?.label ?: if (enabled) R.string.fast_not_logged else R.string.not_yet)}"
    Column(
        modifier.clip(shape).background(fill)
            .border(if (status == FastStatus.TO_MAKE_UP) 2.dp else 1.dp, if (status == FastStatus.TO_MAKE_UP) scheme.tertiary else scheme.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 6.dp)
            .clearAndSetSemantics {
                contentDescription = description
                if (enabled) onClick { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("$number", color = if (enabled) ink else ink.copy(alpha = .4f), style = MaterialTheme.typography.titleMedium)
        when (status) {
            null -> Unit
            FastStatus.TO_MAKE_UP -> Icon(Icons.Default.Refresh, null, Modifier.size(16.dp), tint = scheme.tertiary)
            FastStatus.FED -> Text("–", color = ink, style = MaterialTheme.typography.labelMedium)
            else -> Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = ink)
        }
    }
}

@Composable
private fun MakeUpSection(toMakeUp: Remaining, school: School, onMadeUp: () -> Unit, onSet: (Int) -> Unit) {
    var counting by remember { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.fasts_to_make_up), Modifier.padding(start = 4.dp, top = 10.dp))
    Panel {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton({ counting = true }, Modifier.weight(1f)) {
                Text(
                    pluralStringResource(R.plurals.days, toMakeUp.total, toMakeUp.total), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            TextButton(onMadeUp, enabled = toMakeUp.total > 0) { Text(stringResource(R.string.fast_made_up_one)) }
        }
    }
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val style = MaterialTheme.typography.bodyMedium
        Text(stringResource(R.string.fasts_make_up_hint), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (school == School.MALIKI) {
            Text(stringResource(R.string.fasts_make_up_maliki), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (counting) CountDialog(
        stringResource(R.string.fasts_to_make_up), toMakeUp, { onSet(it); counting = false },
    ) { counting = false }
}

@Composable
private fun MonthTimes(ramadan: Ramadan, today: LocalDate, settings: Settings, modifier: Modifier) {
    val times = remember(ramadan, settings) { ramadan.days.map { it to FastTimes.of(it, settings) } }
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.ramadan_times_note, ramadan.year, settings.place.name), Modifier.padding(horizontal = 4.dp))
        Panel {
            TimesRow(stringResource(R.string.day), stringResource(R.string.suhur_until), stringResource(R.string.iftar), scheme.onSurfaceVariant)
            HorizontalDivider()
            times.forEach { (date, t) ->
                TimesRow(
                    "${ramadan.dayNumber(date)} · ${formatShortDate(date)}",
                    t?.let { formatTime(it.suhurEnd, settings.place.zone) } ?: "–",
                    t?.let { formatTime(it.iftar, settings.place.zone) } ?: "–",
                    if (date == today) scheme.onPrimaryContainer else scheme.onSurface,
                    if (date == today) Modifier.background(scheme.primaryContainer) else Modifier,
                )
            }
        }
        Text(
            stringResource(R.string.ramadan_moon), Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimesRow(day: String, suhur: String, iftar: String, color: Color, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
    Text(day, Modifier.weight(1.4f), color = color, style = style)
    Text(suhur, Modifier.weight(1f), color = color, style = style)
    Text(iftar, Modifier.weight(.7f), color = color, style = style)
}
