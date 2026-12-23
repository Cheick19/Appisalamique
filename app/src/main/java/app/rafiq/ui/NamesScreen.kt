package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rafiq.R
import app.rafiq.data.DivineName
import app.rafiq.data.Names
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
private fun rememberNames(): Names {
    val context = LocalContext.current
    return remember { Names.load(context) }
}

/** Carte « nom du jour » : ouvre directement ce nom. */
@Composable
fun NameCard(day: LocalDate, onOpen: (Int) -> Unit) {
    val list = rememberNames().list
    val index = Names.indexOf(day, list.size)
    EntryCard(
        rememberVectorPainter(Icons.Default.Star), stringResource(R.string.name_of_day, list[index].name), list[index].meaning,
    ) { onOpen(index) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NamesScreen(start: Int, known: Set<String>, onKnown: (String, Boolean) -> Unit, onBack: () -> Unit) {
    val names = rememberNames()
    // -1 : la liste complète.
    var open by rememberSaveable { mutableStateOf(start) }
    val list = rememberLazyListState(maxOf(start, 0))
    val back = { if (open >= 0) open = -1 else onBack() }
    BackHandler(onBack = back)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.names_title)) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        if (open >= 0) NamePages(names.list, open, known, padding, onKnown) { open = -1 }
        else NameList(names, known, list, padding) { open = it }
    }
}

@Composable
private fun NameList(names: Names, known: Set<String>, state: LazyListState, padding: PaddingValues, onOpen: (Int) -> Unit) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    val count = names.list.count { it.name in known }
    Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.names_progress, count, names.list.size), Modifier.weight(1f).padding(start = 4.dp))
            FilterChip(hidden, { hidden = !hidden }, { Text(stringResource(R.string.names_hide)) })
        }
        LinearProgressIndicator(
            { count.toFloat() / names.list.size }, Modifier.fillMaxWidth().padding(vertical = 8.dp), drawStopIndicator = {},
        )
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(names.list, key = { _, n -> n.name }) { i, n -> NameRow(i + 1, n, n.name in known, hidden) { onOpen(i) } }
            item {
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Notice(stringResource(R.string.names_list_note))
                    if (!names.reviewed) Notice(stringResource(R.string.names_unreviewed))
                }
            }
        }
    }
}

@Composable
private fun NameRow(number: Int, name: DivineName, known: Boolean, hidden: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 4.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(
        number.toString(), Modifier.widthIn(min = 28.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary,
    )
    Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name.name, style = MaterialTheme.typography.titleMedium)
            if (known) Icon(Icons.Default.CheckCircle, stringResource(R.string.name_known), tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            if (hidden) stringResource(R.string.names_reveal) else name.meaning,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        name.arabic, Modifier.widthIn(max = 130.dp), style = arabic.copy(fontSize = 22.sp, lineHeight = 40.sp),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun NamePages(
    list: List<DivineName>, start: Int, known: Set<String>, padding: PaddingValues,
    onKnown: (String, Boolean) -> Unit, onClose: () -> Unit,
) {
    val pager = rememberPagerState(start) { list.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    Column(Modifier.padding(padding).fillMaxSize()) {
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            val name = list[index]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            ) { NameContent(index + 1, list.size, name, name.name in known) { onKnown(name.name, it) } }
        }
        PagerButtons(
            previous = if (page == 0) null else ({ scope.launch { pager.animateScrollToPage(page - 1) } }),
            label = stringResource(if (page == list.lastIndex) R.string.guide_done else R.string.guide_next),
        ) { if (page == list.lastIndex) onClose() else scope.launch { pager.animateScrollToPage(page + 1) } }
    }
}

@Composable
private fun NameContent(number: Int, total: Int, name: DivineName, known: Boolean, onKnown: (Boolean) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.name_number, number, total), style = MaterialTheme.typography.bodyMedium)
            Text(name.arabic, style = arabic.copy(fontSize = 44.sp, lineHeight = 92.sp, textAlign = TextAlign.Center))
            Text(name.name, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
    }
    Text(name.meaning, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.name_live), Modifier.padding(top = 14.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary,
    )
    Text(name.live, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyLarge)
    name.verse?.let { VerseBlock(it) }
    name.source?.let { Text(it, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodyLarge) }
    if (!name.exact) Small(stringResource(R.string.name_sense), Modifier.padding(top = 8.dp))
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().toggleable(known, role = Role.Checkbox, onValueChange = onKnown).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(known, null)
        Text(stringResource(R.string.name_known), style = MaterialTheme.typography.bodyLarge)
    }
}
