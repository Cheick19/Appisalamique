package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.DayStep
import app.rafiq.data.Practices
import app.rafiq.data.daySteps
import app.rafiq.domain.Act
import java.time.LocalDate
import java.time.format.TextStyle

/** Étapes du jour ; [keys] : ce dont elles dépendent, pour les recalculer quand on avance. */
@Composable
fun rememberDaySteps(vararg keys: Any?): List<DayStep> {
    val context = LocalContext.current
    val steps by produceState(emptyList<DayStep>(), *keys) { value = context.daySteps() }
    return steps
}

/** « Mon chemin du jour ». [week] : nombre d'étapes faites, par jour. */
@Composable
fun DayPathPanel(steps: List<DayStep>, done: Set<Act>, day: LocalDate, week: Map<Long, Int>, onOpen: (DayStep) -> Unit) {
    if (steps.isEmpty()) {
        // Le temps de la lecture, la place est gardée pour que l'écran ne saute pas.
        Panel(Modifier.height(340.dp)) { SectionTitle(stringResource(R.string.path_title), Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) }
        return
    }
    val count = steps.count { it.act in done }
    Panel {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(stringResource(R.string.path_title), Modifier.weight(1f))
                Text(stringResource(R.string.path_count, count, steps.size), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                stringResource(if (count == steps.size) R.string.path_all_done else R.string.path_intro),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        steps.forEach { StepRow(it, it.act in done) { onOpen(it) } }
        Week(day, week)
    }
}

@Composable
private fun StepRow(step: DayStep, done: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val state = stringResource(if (done) R.string.step_done else R.string.step_to_do)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).semantics { stateDescription = state }
            .heightIn(min = 64.dp).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Dot(done, 28)
        Column(Modifier.weight(1f)) {
            Text(stringResource(step.act.title), style = MaterialTheme.typography.labelLarge, color = scheme.tertiary)
            // Une fois l'étape faite, le contenu suivant est proposé sans être demandé.
            val follows = done && step.act != Act.PRACTICE
            Text(if (follows) stringResource(R.string.step_done) else step.title, style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    follows -> stringResource(R.string.step_then, step.title)
                    done -> stringResource(R.string.step_done)
                    else -> step.detail
                },
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
    }
}

@Composable
private fun Dot(done: Boolean, size: Int) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(size.dp).then(
            if (done) Modifier.background(scheme.primary, CircleShape) else Modifier.border(2.dp, scheme.outline, CircleShape),
        ),
        contentAlignment = Alignment.Center,
    ) { if (done) Icon(Icons.Default.Check, null, Modifier.size((size * 2 / 3).dp), tint = scheme.onPrimary) }
}

/** Les sept derniers jours. On montre ce qui a été fait, sans compter ce qui ne l'a pas été. */
@Composable
private fun Week(day: LocalDate, week: Map<Long, Int>) {
    val days = (6L downTo 0L).map { day.minusDays(it) }
    val active = days.count { (week[it.toEpochDay()] ?: 0) > 0 }
    val description = stringResource(R.string.path_week, active)
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, Arrangement.SpaceBetween) {
            days.forEach {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Small(it.dayOfWeek.getDisplayName(TextStyle.NARROW, locale))
                    Dot((week[it.toEpochDay()] ?: 0) > 0, 22)
                }
            }
        }
        if (active > 0) Small(description, Modifier.clearAndSetSemantics {})
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(day: LocalDate, done: Boolean, onDone: (Boolean) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val practices = remember { Practices.load(context) }
    val practice = practices.of(day)
    Scaffold(
        topBar = {
            TopAppBar({ Text(stringResource(R.string.act_practice)) }, navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            })
        },
        bottomBar = {
            val modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)
            if (done) OutlinedButton({ onDone(false) }, modifier) {
                Icon(Icons.Default.Check, null)
                Text(stringResource(R.string.practice_undo), Modifier.padding(start = 8.dp))
            } else Button({ onDone(true); onBack() }, modifier) { Text(stringResource(R.string.practice_do)) }
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Illustration(practice.image, Modifier.fillMaxWidth().height(180.dp).padding(bottom = 16.dp))
            SectionTitle(practice.title, Modifier.padding(bottom = 8.dp))
            Text(practice.body, style = MaterialTheme.typography.bodyLarge)
            Small(practice.source, Modifier.padding(top = 10.dp))
            practice.recitations.forEach { RecitationBlock(it) }
            if (!practices.reviewed) Column(Modifier.padding(top = 20.dp)) { Notice(stringResource(R.string.practice_unreviewed)) }
        }
    }
}
