package app.rafiq.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Quran
import app.rafiq.data.ReadingPlan
import app.rafiq.data.VersePlace

private val durations = listOf(30, 60, 120, 240)

/** [compact] : une seule ligne tant qu'aucun plan n'est choisi. Lire tout le Coran, une partie par jour. Aucun retard n'est affiché : on reprend là où l'on s'est arrêté. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingPlanPanel(compact: Boolean, plan: ReadingPlan?, lastRead: Pair<Int, Int>?, onPlan: (ReadingPlan?) -> Unit, onRead: (Int, Int) -> Unit) {
    val quran = rememberQuran() ?: return
    var open by rememberSaveable { mutableStateOf(!compact) }
    if (plan == null && !open) {
        EntryCard(painterResource(R.drawable.ic_book), stringResource(R.string.plan_title), stringResource(R.string.plan_summary)) { open = true }
        return
    }
    var stopping by remember { mutableStateOf(false) }
    if (stopping) AlertDialog(
        onDismissRequest = { stopping = false },
        title = { Text(stringResource(R.string.plan_change)) },
        text = { Text(stringResource(R.string.plan_change_warning)) },
        confirmButton = { TextButton({ stopping = false; onPlan(null) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton({ stopping = false }) { Text(stringResource(R.string.cancel)) } },
    )
    Panel {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.plan_title), style = MaterialTheme.typography.titleMedium)
            when {
                plan == null -> {
                    Text(stringResource(R.string.plan_intro))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        durations.forEach { days ->
                            OutlinedButton({ onPlan(ReadingPlan(days, 0)) }) {
                                Text(if (days == 30) stringResource(R.string.plan_month) else stringResource(R.string.plan_months, days / 30))
                            }
                        }
                    }
                    Small(stringResource(R.string.plan_source))
                }
                plan.isFinished -> {
                    Text(stringResource(R.string.plan_finished))
                    Button({ onPlan(null) }) { Text(stringResource(R.string.plan_again)) }
                }
                else -> {
                    val (from, to) = remember(plan) { quran.portion(plan.done, plan.parts) }
                    LinearProgressIndicator({ plan.done / plan.parts.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                    Text(stringResource(R.string.plan_part, plan.done + 1, plan.parts), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.plan_range, quran.label(from), quran.label(to)))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({
                            // Reprend au dernier verset lu s'il est dans la partie du jour.
                            val start = lastRead?.let { VersePlace(it.first, it.second) }?.takeIf { it in from..to } ?: from
                            onRead(start.surah, start.verse)
                        }) { Text(stringResource(R.string.plan_read)) }
                        OutlinedButton({ onPlan(plan.copy(done = plan.done + 1)) }) { Text(stringResource(R.string.plan_done)) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (plan.done > 0) TextButton({ onPlan(plan.copy(done = plan.done - 1)) }) { Text(stringResource(R.string.plan_undo)) }
                        // Ne pas effacer une progression d'un seul geste.
                        TextButton({ if (plan.done > 0) stopping = true else onPlan(null) }) { Text(stringResource(R.string.plan_change)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Quran.label(place: VersePlace) = stringResource(R.string.plan_place, surah(place.surah).name, place.verse)
