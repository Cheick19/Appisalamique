package app.rafiq.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.PrayerStatus
import app.rafiq.domain.Act
import app.rafiq.domain.DailyProgram
import app.rafiq.domain.DayTimes
import app.rafiq.domain.Hijri
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.PrayerSlot
import app.rafiq.domain.Profile
import app.rafiq.domain.Settings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TodayScreen(
    now: Instant,
    day: LocalDate,
    settings: Settings,
    logs: Logs,
    actsDone: Set<Act>,
    onStatus: (LocalDate, Prayer, PrayerStatus?) -> Unit,
    onAct: (Act, Boolean) -> Unit,
    onSettings: () -> Unit,
    onGuide: () -> Unit,
    onInvocations: (Act) -> Unit,
    onQuran: () -> Unit,
    lessonsDone: Set<String>,
    onCourse: () -> Unit,
    onName: (Int) -> Unit,
    fastsToMakeUp: Int,
    onRamadan: () -> Unit,
    onHajj: () -> Unit,
    path: @Composable () -> Unit,
    onTasbih: () -> Unit,
    onKahf: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val civilDate = now.atZone(settings.place.zone).toLocalDate()
    val times = remember(day, settings) { PrayerCalculator.day(day, settings) }
    val next = remember(now, settings) { PrayerCalculator.next(now, settings) }
    val program = remember(day, settings) {
        DailyProgram.of(day, Hijri.of(day, settings.hijriOffset), settings.profile)
    }
    var editing by remember { mutableStateOf<Prayer?>(null) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(formatDate(civilDate).replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.titleLarge)
                Text(
                    Hijri.of(civilDate, settings.hijriOffset).format(resources),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings)) }
        }

        if (next == null || times == null) {
            Panel { Text(stringResource(R.string.not_available), Modifier.padding(18.dp)) }
        } else {
            NextPrayerCard(now, next, times, settings)
        }

        path()
        TasbihCard(onTasbih)
        RamadanCard(now, settings, fastsToMakeUp, onRamadan)
        // Du début de dhou al-qi'da aux derniers jours de Mina.
        val hijri = Hijri.of(civilDate, settings.hijriOffset)
        if (hijri.month == 11 || hijri.month == 12 && hijri.day <= 13) HajjCard(onHajj)
        if (settings.profile == Profile.NEW_MUSLIM) GuideCard(onGuide)
        CourseCard(lessonsDone, onCourse)
        NameCard(civilDate, onName)

        SectionTitle(
            if (day == civilDate) stringResource(R.string.my_prayers) else stringResource(R.string.prayers_of, formatDate(day)),
            Modifier.padding(start = 4.dp, top = 10.dp),
        )
        PrayerLogPanel(now, times, day, settings, logs) { editing = it }

        SectionTitle(stringResource(R.string.my_program), Modifier.padding(start = 4.dp, top = 10.dp))
        Panel {
            program.groupBy { it.moment }.forEach { (moment, acts) ->
                Text(
                    stringResource(moment.label), Modifier.padding(start = 18.dp, top = 12.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary,
                )
                acts.forEach { act ->
                    val open = when {
                        act.hasInvocations -> ({ onInvocations(act) })
                        act == Act.QURAN -> onQuran
                        act == Act.FAST_RAMADAN -> onRamadan
                        act == Act.FRIDAY_KAHF -> onKahf
                        else -> null
                    }
                    ActRow(act, act in actsDone, open) { onAct(act, it) }
                }
            }
        }
        Text(
            stringResource(R.string.program_hint), Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    editing?.let { p -> StatusDialog(p, day, logs[day.toEpochDay() to p], onStatus) { editing = null } }
}

/** Avec [onOpen], la ligne ouvre un contenu et seule la case se coche. */
@Composable
private fun ActRow(act: Act, done: Boolean, onOpen: (() -> Unit)?, onChange: (Boolean) -> Unit) {
    val title = stringResource(act.title)
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (onOpen != null) Modifier.clickable(onClick = onOpen)
                else Modifier.toggleable(done, role = Role.Checkbox, onValueChange = onChange),
            )
            .heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (onOpen != null) {
            // Zone tactile de 48 dp sans décaler la case par rapport aux autres lignes.
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Checkbox(
                    done, onChange,
                    Modifier.requiredSize(48.dp).semantics { contentDescription = title },
                )
            }
        } else {
            Checkbox(done, onCheckedChange = null)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(act.source), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onOpen != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Couleurs du ciel selon la prière qui approche. */
private fun sky(now: Instant, next: Prayer, times: DayTimes): List<Color> = when {
    next == Prayer.FAJR -> listOf(Color(0xFF0B1030), Color(0xFF2A3468))
    next == Prayer.DHUHR && now < times.sunrise -> listOf(Color(0xFF26316E), Color(0xFF9A5B68))
    next == Prayer.DHUHR -> listOf(Color(0xFF1B4E88), Color(0xFF3A7AB0))
    next == Prayer.ASR -> listOf(Color(0xFF1D5A92), Color(0xFF3B7FA6))
    next == Prayer.MAGHRIB -> listOf(Color(0xFF2F4D7E), Color(0xFFA8662F))
    else -> listOf(Color(0xFF3A2358), Color(0xFFA94E36))
}

@Composable
private fun NextPrayerCard(now: Instant, next: PrayerSlot, times: DayTimes, settings: Settings) {
    val left = Duration.between(now, next.time)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(sky(now, next.prayer, times))).padding(22.dp),
    ) {
        Row {
            Text(stringResource(R.string.next_prayer), Modifier.weight(1f), color = Color.White.copy(alpha = .85f))
            Text(settings.place.name, color = Color.White.copy(alpha = .85f))
        }
        Text(
            stringResource(next.prayer.label(next.date)), Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.headlineSmall, color = Color.White,
        )
        Text(formatTime(next.time, settings.place.zone), style = MaterialTheme.typography.displayLarge, color = Color.White)
        Text(
            if (left < Duration.ofMinutes(1)) stringResource(R.string.in_less_than_minute)
            else stringResource(R.string.in_time, formatDuration(left)),
            style = MaterialTheme.typography.titleMedium, color = Color.White,
        )
        SunArc(now, times, Modifier.fillMaxWidth().height(96.dp).padding(top = 14.dp))
    }
}

/** Course du soleil entre lever et coucher ; les points marquent Dhuhr et Asr. */
@Composable
private fun SunArc(now: Instant, times: DayTimes, modifier: Modifier) = Canvas(modifier) {
    val sunset = times.prayers.getValue(Prayer.MAGHRIB)
    val daylight = Duration.between(times.sunrise, sunset).seconds.toFloat()
    fun progress(t: Instant) = Duration.between(times.sunrise, t).seconds / daylight

    val horizon = size.height - 8.dp.toPx()
    val rx = size.width / 2 - 14.dp.toPx()
    val ry = horizon - 12.dp.toPx()
    fun point(p: Float) = Offset(
        size.width / 2 - rx * cos(PI * p).toFloat(),
        horizon - ry * sin(PI * p).toFloat(),
    )

    drawLine(Color.White.copy(alpha = .35f), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
    drawArc(
        Color.White.copy(alpha = .4f), 180f, 180f, false,
        Offset(size.width / 2 - rx, horizon - ry), Size(rx * 2, ry * 2),
        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
    )
    listOf(Prayer.DHUHR, Prayer.ASR).forEach {
        drawCircle(Color.White, 3.5.dp.toPx(), point(progress(times.prayers.getValue(it))))
    }
    val p = progress(now)
    if (p in 0f..1f) {
        drawCircle(Saffron.copy(alpha = .3f), 14.dp.toPx(), point(p))
        drawCircle(Saffron, 8.dp.toPx(), point(p))
    }
}
