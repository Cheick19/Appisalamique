package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Invocation
import app.rafiq.data.InvocationSet
import app.rafiq.data.Invocations
import app.rafiq.domain.Act
import app.rafiq.domain.Profile
import kotlinx.coroutines.launch

/** Actes du programme qui ouvrent une série d'invocations. */
private val setOfAct = mapOf(Act.MORNING_ADHKAR to "morning", Act.EVENING_ADHKAR to "evening", Act.SLEEP to "sleep")

val Act.hasInvocations get() = this in setOfAct

/** Ouvre la série de [start], ou la liste des séries si [start] est nul. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvocationsScreen(start: Act?, profile: Profile, onDone: (Act) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val content = remember { Invocations.load(context) }
    var openId by rememberSaveable { mutableStateOf(setOfAct[start]) }
    val set = content.sets.firstOrNull { it.id == openId }
    val back = { if (set != null && start == null) openId = null else onBack() }
    BackHandler(onBack = back)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(set?.title ?: stringResource(R.string.invocations)) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        if (set == null) {
            SetList(content, padding) { openId = it.id }
        } else {
            Session(set, content.reviewed, profile, padding) {
                onDone(setOfAct.entries.first { it.value == set.id }.key)
                back()
            }
        }
    }
}

@Composable
private fun SetList(content: Invocations, padding: PaddingValues, onOpen: (InvocationSet) -> Unit) = Column(
    Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    if (!content.reviewed) Notice(stringResource(R.string.invocations_unreviewed))
    val learn = LocalLearn.current
    Panel {
        val due = learn.due
        NavRow(
            stringResource(R.string.learn_title),
            if (due > 0) pluralStringResource(R.plurals.learn_due_count, due, due) else stringResource(R.string.learn_summary),
        ) { learn.open(null) }
    }
    Panel { content.sets.forEach { NavRow(it.title, it.summary) { onOpen(it) } } }
    Small(stringResource(R.string.guide_sources) + "\n" + content.sources.joinToString("\n"), Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun Session(set: InvocationSet, reviewed: Boolean, profile: Profile, padding: PaddingValues, onDone: () -> Unit) {
    // Un nouveau musulman commence par la version courte.
    var short by rememberSaveable { mutableStateOf(profile == Profile.NEW_MUSLIM) }
    val items = if (short) set.items.filter { it.essential } else set.items

    Column(Modifier.padding(padding).fillMaxSize()) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(short, { short = true }, { Text(stringResource(R.string.invocations_short)) })
            FilterChip(!short, { short = false }, { Text(stringResource(R.string.invocations_full)) })
        }
        key(short) { Pages(items, reviewed, onDone) }
    }
}

@Composable
private fun Pages(items: List<Invocation>, reviewed: Boolean, onDone: () -> Unit) {
    var counts by rememberSaveable { mutableStateOf(List(items.size) { 0 }) }
    val pager = rememberPagerState { items.size }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    KeepScreenOn()

    val page = pager.currentPage
    val item = items[page]
    val last = page == items.lastIndex
    fun goTo(target: Int) = scope.launch { pager.animateScrollToPage(target) }
    fun next() { if (last) onDone() else goTo(page + 1) }

    Column(Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            { (page + 1f) / items.size }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), drawStopIndicator = {},
        )
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                val shown = items[index]
                Small(stringResource(R.string.invocation_number, index + 1, items.size))
                shown.hint?.let { Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge) }
                RecitationBlock(shown.text, shown.source)
                if (index == 0 && !reviewed) Small(stringResource(R.string.invocations_unreviewed), Modifier.padding(top = 14.dp))
            }
        }
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
            val count = counts[page]
            val complete = count >= item.repeat
            Button(
                {
                    if (!complete) counts = counts.toMutableList().also { it[page]++ }
                    if (count + 1 >= item.repeat) {
                        if (item.repeat > 1) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        next()
                    }
                },
                Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Text(
                    when {
                        item.repeat > 1 && !complete -> stringResource(R.string.invocation_count, count, item.repeat)
                        last -> stringResource(R.string.guide_done)
                        else -> stringResource(R.string.guide_next)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Row {
                TextButton({ goTo(page - 1) }, enabled = page > 0) { Text(stringResource(R.string.guide_previous)) }
                Spacer(Modifier.weight(1f))
                if (item.repeat > 1 && !complete) {
                    TextButton(::next) { Text(stringResource(if (last) R.string.guide_done else R.string.invocation_skip)) }
                }
            }
        }
    }
}

/** Carte d'entrée vers les invocations. */
@Composable
fun InvocationsCard(onClick: () -> Unit) {
    val due = LocalLearn.current.due
    EntryCard(
        painterResource(R.drawable.ic_dua), stringResource(R.string.invocations),
        if (due > 0) pluralStringResource(R.plurals.learn_due_count, due, due) else stringResource(R.string.invocations_card), onClick,
    )
}
