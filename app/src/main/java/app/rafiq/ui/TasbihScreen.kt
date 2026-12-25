package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Dhikr
import app.rafiq.data.DhikrStep
import app.rafiq.data.Tasbih
import app.rafiq.data.TasbihStore
import java.time.LocalDate

@Composable
fun TasbihCard(onClick: () -> Unit) = EntryCard(
    painterResource(R.drawable.ic_beads), stringResource(R.string.tasbih), stringResource(R.string.tasbih_card), onClick,
)

private const val EDIT = "composer"
private const val PICK = "choisir"

@Composable
fun TasbihScreen(day: LocalDate, onDone: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val content = remember { Tasbih.load(context) }
    val store = remember { TasbihStore(context) }
    var mine by remember { mutableStateOf(store.wird(content.texts)) }
    fun save(steps: List<DhikrStep>) { mine = steps; store.setWird(steps) }
    val plain = Dhikr.plain(stringResource(R.string.tasbih_plain))
    val wird = Dhikr.wird(stringResource(R.string.wird_mine), mine)
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var group by rememberSaveable { mutableIntStateOf(0) }
    val back = { when (open) { null -> onBack(); PICK -> open = EDIT; else -> open = null } }
    BackHandler(onBack = back)

    val dhikr = when (open) {
        plain.id -> plain
        wird.id -> wird.takeIf { mine.isNotEmpty() }
        else -> content.groups.flatMap { it.items }.firstOrNull { it.id == open }
    }
    if (dhikr != null) TasbihCounter(dhikr, day, store, { onDone(dhikr.id) }, back)
    else when (open) {
        EDIT -> WirdEditor(mine, ::save, { open = PICK }, back)
        PICK -> Page(stringResource(R.string.wird_pick), back) {
            content.groups.forEach { g ->
                val items = g.items.filter { !it.isSeries }
                if (items.isNotEmpty()) {
                    SectionTitle(g.title, Modifier.padding(start = 4.dp, top = 6.dp))
                    Panel { items.forEach { d -> NavRow(d.title, d.steps[0].text!!.phonetic) { save(mine + d.steps[0]); open = EDIT } } }
                }
            }
        }
        else -> Page(stringResource(R.string.tasbih), back) {
            Text(
                stringResource(R.string.tasbih_intro), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Panel {
                NavRow(plain.title, stringResource(R.string.tasbih_plain_d)) { open = plain.id }
                NavRow(
                    wird.title,
                    if (mine.isEmpty()) stringResource(R.string.wird_empty) else mine.joinToString(" · ") { "${it.title} ${it.count}" },
                ) { open = if (mine.isEmpty()) EDIT else wird.id }
                if (mine.isNotEmpty()) TextButton({ open = EDIT }) { Text(stringResource(R.string.wird_edit)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                content.groups.forEachIndexed { i, g -> FilterChip(group == i, { group = i }, { Text(g.title) }) }
            }
            Panel {
                content.groups[group].items.forEach { d ->
                    val count = if (d.isSeries) 0 else store.count(d.id, day)
                    NavRow(d.title, when {
                        count > 0 -> stringResource(R.string.tasbih_today, count)
                        d.isSeries -> d.steps.filter { it.count > 1 }.joinToString(" + ") { "${it.count}" }
                        d.free -> d.steps[0].text!!.phonetic
                        else -> stringResource(R.string.tasbih_times, d.steps[0].text!!.phonetic, d.steps[0].count)
                    }) { open = d.id }
                }
            }
            Small(stringResource(R.string.tasbih_fingers), Modifier.padding(horizontal = 4.dp))
            if (!content.reviewed) Notice(stringResource(R.string.tasbih_unreviewed))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable () -> Unit) = Scaffold(
    topBar = {
        TopAppBar({ Text(title) }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } })
    },
) { padding ->
    Column(
        Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { content() }
}

/** On choisit ses zikr et ses nombres. L'application ne juge pas un wird : elle dit seulement ce qui est rapporté. */
@Composable
private fun WirdEditor(steps: List<DhikrStep>, onSave: (List<DhikrStep>) -> Unit, onPick: () -> Unit, onBack: () -> Unit) {
    // -1 : un nouveau zikr écrit par l'utilisateur.
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    editing?.let { i ->
        StepEditor(steps.getOrNull(i), i > 0, onBack = { editing = null }, onUp = {
            onSave(steps.toMutableList().apply { add(i - 1, removeAt(i)) }); editing = null
        }, onRemove = { onSave(steps.filterIndexed { k, _ -> k != i }); editing = null }) { step ->
            onSave(if (i < 0) steps + step else steps.mapIndexed { k, s -> if (k == i) step else s }); editing = null
        }
        return
    }
    Page(stringResource(R.string.wird_mine), onBack) {
        Text(
            stringResource(R.string.wird_intro), Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (steps.isNotEmpty()) Panel {
            steps.forEachIndexed { i, s -> NavRow("${i + 1}. ${s.title}", stringResource(R.string.wird_count, s.count)) { editing = i } }
        }
        Button(onPick, Modifier.fillMaxWidth()) { Text(stringResource(R.string.wird_pick)) }
        TextButton({ editing = -1 }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.wird_write)) }
        Small(stringResource(R.string.wird_note), Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun StepEditor(old: DhikrStep?, canGoUp: Boolean, onBack: () -> Unit, onUp: () -> Unit, onRemove: () -> Unit, onSave: (DhikrStep) -> Unit) {
    BackHandler(onBack = onBack)
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var count by rememberSaveable { mutableStateOf("${old?.count ?: 100}") }
    val number = count.toIntOrNull()?.takeIf { it in 1..10_000 }
    Page(old?.title ?: stringResource(R.string.wird_write), onBack) {
        if (old?.text == null) OutlinedTextField(name, { name = it.take(120) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.wird_name)) })
        OutlinedTextField(
            count, { v -> count = v.filter { it in '0'..'9' }.take(5) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.wird_number)) },
            singleLine = true, isError = number == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Button({ onSave(DhikrStep(old?.text, number!!, if (old?.text == null) name.trim() else null)) }, Modifier.fillMaxWidth(), enabled = number != null && (old?.text != null || name.isNotBlank())) {
            Text(stringResource(R.string.wird_save))
        }
        if (old != null) Row {
            if (canGoUp) TextButton(onUp) { Text(stringResource(R.string.wird_up)) }
            TextButton(onRemove) { Text(stringResource(R.string.wird_remove)) }
        }
    }
}
