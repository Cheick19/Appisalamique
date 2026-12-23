package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rafiq.R
import app.rafiq.data.Course
import app.rafiq.data.PrayerStatus
import app.rafiq.data.VerseRef
import app.rafiq.data.WeekStats
import app.rafiq.data.surahs
import app.rafiq.domain.Goal
import app.rafiq.domain.GoalKind
import app.rafiq.domain.suggestedGoals
import app.rafiq.domain.weekOf
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate

private const val WEEKS_BACK = 8L

@get:PluralsRes
private val GoalKind.label get() = when (this) {
    GoalKind.ON_TIME -> R.plurals.goal_on_time
    GoalKind.VERSES -> R.plurals.goal_verses
    GoalKind.LESSONS -> R.plurals.goal_lessons
    GoalKind.PRACTICE -> R.plurals.goal_practice
}

@Composable
private fun Goal.text() = pluralStringResource(kind.label, target, target)

/** Accueil : l'objectif en cours, ou le vendredi, le bilan à lire. */
@Composable
fun WeekCard(day: LocalDate, current: WeekStats, onOpen: (LocalDate) -> Unit) {
    val icon = rememberVectorPainter(Icons.Default.DateRange)
    val goal = current.goal
    if (goal != null) {
        val done = current.done(goal.kind)
        EntryCard(
            icon, stringResource(R.string.goal_title),
            if (done >= goal.target) stringResource(R.string.goal_reached, goal.text())
            else stringResource(R.string.goal_progress, goal.text(), done, goal.target),
        ) { onOpen(weekOf(day)) }
    } else if (day.dayOfWeek == DayOfWeek.FRIDAY) {
        EntryCard(icon, stringResource(R.string.act_week), stringResource(R.string.week_ready)) { onOpen(weekOf(day).minusWeeks(1)) }
    }
}

/** [start] : vendredi de la semaine à montrer d'abord. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekScreen(day: LocalDate, start: LocalDate, load: (LocalDate) -> Flow<WeekStats>, onGoal: (LocalDate, Goal?) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val current = weekOf(day)
    var shown by rememberSaveable { mutableLongStateOf(start.toEpochDay()) }
    val week = LocalDate.ofEpochDay(shown)
    val now by remember(current) { load(current) }.collectAsStateWithLifecycle(null)
    val last by remember(current) { load(current.minusWeeks(1)) }.collectAsStateWithLifecycle(null)
    Scaffold(
        topBar = {
            TopAppBar({ Text(stringResource(R.string.act_week)) }, navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            })
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ shown -= 7 }, enabled = week > current.minusWeeks(WEEKS_BACK)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_week))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(
                            when (week) {
                                current -> R.string.week_current
                                current.minusWeeks(1) -> R.string.week_last
                                else -> R.string.week_past
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.week_dates, formatShortDate(week), formatShortDate(week.plusDays(6))),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                IconButton({ shown += 7 }, enabled = week < current) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_week))
                }
            }
            val stats by key(week) { remember { load(week) }.collectAsStateWithLifecycle(null) }
            val (weekNow, weekBefore) = now to last
            // Tout s'affiche ensemble, pour que l'écran ne saute pas.
            stats?.let { shownStats ->
                if (weekNow == null || weekBefore == null) return@let
                Stats(shownStats, week == current)
                GoalChoice(weekNow, weekBefore) { onGoal(current, it) }
                VerseBlock(remember { VerseRef(59, 18..18) })
            }
        }
    }
}

/** On montre ce qui a été fait ; ce qui ne l'a pas été n'est pas listé. */
@Composable
private fun Stats(week: WeekStats, current: Boolean) {
    val context = LocalContext.current
    val names = remember { context.surahs().associate { it.id to it.name } }
    val titles by produceState(emptyMap<String, String>()) { value = Course.load(context).lessons.associate { it.id to it.title } }
    if (week.isEmpty) Notice(stringResource(if (current) R.string.week_empty_now else R.string.week_empty))
    else Panel {
        val statuses = PrayerStatus.entries.mapNotNull { s -> week.prayers[s]?.let { stringResource(s.label) + " : $it" } }
        // Une semaine où tout est à rattraper ou dispensé garde sa ligne.
        if (statuses.isNotEmpty()) Line(pluralStringResource(R.plurals.week_prayers, week.prayed, week.prayed), statuses.joinToString("\n"))
        Line(R.plurals.week_verses, week.versesLearned, week.verses.entries.joinToString { (id, n) -> "${names[id]} ($n)" })
        Line(R.plurals.week_reviews, week.reviews.size, week.reviews.mapNotNull(names::get).joinToString())
        Line(R.plurals.week_lessons, week.lessons.size, week.lessons.mapNotNull(titles::get).joinToString("\n"))
        Line(R.plurals.week_practices, week.done(GoalKind.PRACTICE))
        Line(R.plurals.week_invocations, week.invocations)
        Line(R.plurals.week_quran, week.quranDays)
    }
    if (!current) week.goal?.let { goal ->
        val done = week.done(goal.kind)
        Notice(
            if (done >= goal.target) stringResource(R.string.week_goal_reached, goal.text())
            else stringResource(R.string.week_goal_part, goal.text(), done, goal.target),
        )
    }
}

@Composable
private fun Line(@PluralsRes id: Int, count: Int, detail: String = "") {
    if (count > 0) Line(pluralStringResource(id, count, count), detail)
}

@Composable
private fun Line(title: String, detail: String) = Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (detail.isNotEmpty()) {
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GoalChoice(now: WeekStats, last: WeekStats, onGoal: (Goal?) -> Unit) {
    val chosen = now.goal
    val goals = remember(last) { suggestedGoals(GoalKind.entries.associateWith(last::done)) }
    SectionTitle(stringResource(R.string.goal_title), Modifier.padding(start = 4.dp, top = 6.dp))
    Panel {
        Column(Modifier.selectableGroup()) {
            goals.forEachIndexed { i, proposed ->
                // La cible choisie ne bouge plus.
                val goal = chosen?.takeIf { it.kind == proposed.kind } ?: proposed
                val done = now.done(goal.kind)
                Row(
                    Modifier.fillMaxWidth().selectable(goal == chosen, role = Role.RadioButton) { onGoal(goal) }
                        .heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RadioButton(goal == chosen, null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(goal.text(), style = MaterialTheme.typography.titleMedium)
                        // Cinq prières par semaine est un palier, pas la règle.
                        if (goal.kind == GoalKind.ON_TIME) Small(stringResource(R.string.goal_on_time_note))
                        if (goal == chosen) {
                            LinearProgressIndicator({ (done / goal.target.toFloat()).coerceAtMost(1f) }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                            Small(
                                if (done >= goal.target) stringResource(R.string.goal_done)
                                else stringResource(R.string.path_count, done, goal.target),
                            )
                        } else if (i == 0 && chosen == null) Small(stringResource(R.string.goal_advised))
                    }
                }
            }
        }
        if (chosen != null) TextButton({ onGoal(null) }, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.goal_remove)) }
    }
}
