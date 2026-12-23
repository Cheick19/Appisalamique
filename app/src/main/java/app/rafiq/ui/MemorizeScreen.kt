package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.audio.AudioState
import app.rafiq.data.Quran
import app.rafiq.data.Surah
import app.rafiq.domain.Memo
import app.rafiq.domain.Recall
import app.rafiq.rafiq
import java.time.LocalDate

typealias Memos = Map<Int, Memo>

/** La Fatiha, puis de la fin vers le début : les sourates courtes d'abord. */
val memorizable = listOf(1) + (114 downTo 78)

fun Memos.due(today: LocalDate) = values.filter { it.isDue(today) }.sortedBy { it.review }

/** Carte d'accueil, seulement quand une révision attend. */
@Composable
fun ReviewCard(memos: Memos, today: LocalDate, onOpen: (Int) -> Unit) {
    val due = memos.due(today).ifEmpty { return }
    val quran = rememberQuran() ?: return
    EntryCard(
        painterResource(R.drawable.ic_book), stringResource(R.string.memo_review_card, quran.surah(due.first().surah).name),
        if (due.size == 1) stringResource(R.string.memo_review_card_d) else stringResource(R.string.memo_due_count, due.size),
    ) { onOpen(due.first().surah) }
}

/** [start] : sourate à ouvrir directement, null pour la liste. */
@Composable
fun MemorizeScreen(start: Int?, memos: Memos, today: LocalDate, onSave: (Memo) -> Unit, onForget: (Int) -> Unit, onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(start) }
    val quran = rememberQuran() ?: return
    val id = open
    if (id == null) MemoList(quran, memos, today, { open = it }, onBack)
    else key(id) {
        MemoSurah(quran, quran.surah(id), memos[id] ?: Memo(id), today, onSave, { onForget(id); open = null }) { open = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemoList(quran: Quran, memos: Memos, today: LocalDate, onOpen: (Int) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val due = memos.due(today)
    val learning = memorizable.mapNotNull { memos[it] }.filter { it.review == null }
    val known = memos.values.filter { it.review != null && it !in due }.sortedBy { it.review }
    val rest = memorizable.filter { it !in memos }
    Scaffold(
        topBar = {
            TopAppBar({ Text(stringResource(R.string.memo_title)) }, navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            })
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
            item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.memo_intro))
                    Small(stringResource(R.string.memo_sources))
                }
            }
            section(R.string.memo_due, due.map { it.surah }, onOpen, quran) { stringResource(R.string.memo_due_d) }
            section(R.string.memo_learning, learning.map { it.surah }, onOpen, quran) {
                stringResource(R.string.memo_progress, memos.getValue(it.id).verses, it.verseCount)
            }
            section(R.string.memo_known, known.map { it.surah }, onOpen, quran) {
                stringResource(R.string.memo_next, formatDate(memos.getValue(it.id).review!!))
            }
            section(R.string.memo_choose, rest, onOpen, quran) {
                val verses = pluralStringResource(R.plurals.verses, it.verseCount, it.verseCount)
                if (quran.clips(it.id) != null) stringResource(R.string.memo_with_clips, verses) else verses
            }
            item { Column(Modifier.padding(vertical = 16.dp)) { Notice(stringResource(R.string.memo_teacher)) } }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: Int, ids: List<Int>, onOpen: (Int) -> Unit, quran: Quran, summary: @Composable (Surah) -> String,
) {
    if (ids.isEmpty()) return
    item(key = "t$title") { SectionTitle(stringResource(title), Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp)) }
    items(ids, key = { it }) { id ->
        val surah = quran.surah(id)
        NavRow(surah.name, summary(surah)) { onOpen(id) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemoSurah(
    quran: Quran, surah: Surah, memo: Memo, today: LocalDate, onSave: (Memo) -> Unit, onForget: () -> Unit, onBack: () -> Unit,
) {
    val whole = memo.verses >= surah.verseCount
    var verse by rememberSaveable { mutableIntStateOf(if (whole) 1 else memo.verses + 1) }
    // Nombre de versets à réciter d'affilée ; 0 : on apprend le verset affiché.
    var reciting by rememberSaveable { mutableIntStateOf(if (whole) surah.verseCount else 0) }
    var forgetting by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    val playback = LocalContext.current.rafiq.playback
    DisposableEffect(surah.id) { onDispose { playback.stopAll(surah.track.id) } }

    if (forgetting) AlertDialog(
        onDismissRequest = { forgetting = false },
        title = { Text(stringResource(R.string.memo_forget)) },
        text = { Text(stringResource(R.string.memo_forget_d, surah.name)) },
        confirmButton = { TextButton(onForget) { Text(stringResource(R.string.memo_forget_yes)) } },
        dismissButton = { TextButton({ forgetting = false }) { Text(stringResource(R.string.cancel)) } },
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(surah.name) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    if (memo.verses > 0) IconButton({ forgetting = true }) { Icon(Icons.Default.Delete, stringResource(R.string.memo_forget)) }
                },
            )
        },
        bottomBar = {
            if (reciting == 0) PagerButtons(
                previous = if (verse > 1) ({ verse-- }) else null,
                label = stringResource(if (verse > memo.verses) R.string.memo_know else R.string.memo_next_verse),
            ) {
                val new = verse > memo.verses
                onSave(memo.learned(verse, surah.verseCount, today))
                when {
                    verse == surah.verseCount -> reciting = verse
                    // Relier chaque nouveau verset aux précédents.
                    new && verse > 1 -> reciting = verse
                    else -> verse++
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        if (reciting == 0) key(verse) { LearnVerse(quran, surah, verse, modifier) }
        else key(reciting) {
            Recite(
                quran, surah, reciting, memo, today, modifier,
                onContinue = { reciting = 0; verse++ },
                onAgain = { reciting = 0; if (whole) verse = 1 },
                onRecall = { onSave(memo.recited(it, today)); onBack() },
            )
        }
    }
}

private enum class Hide(val label: Int) { NONE(R.string.memo_see), HALF(R.string.memo_half), ALL(R.string.memo_hidden) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnVerse(quran: Quran, surah: Surah, verse: Int, modifier: Modifier) {
    val verses = remember(surah.id) { quran.verses(surah.id) }
    var hide by rememberSaveable { mutableStateOf(Hide.NONE) }
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LinearProgressIndicator({ verse / surah.verseCount.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {})
        Text(stringResource(R.string.memo_verse, verse, surah.verseCount), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Hide.entries.forEach { FilterChip(hide == it, { hide = it }, { Text(stringResource(it.label)) }) }
        }
        Panel {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                if (verse == 1) verses.basmala?.let { Basmala(it) }
                HiddenVerse(verses.list[verse - 1], verse, hide) { hide = Hide.NONE }
                if (hide == Hide.NONE) {
                    val meaning = quran.meanings(surah.id)[verse - 1]
                    Text(meaning.text, Modifier.padding(vertical = 6.dp))
                    meaning.notes?.let { Footnotes(it) }
                }
            }
        }
        VerseListening(quran, surah, verse)
        Practice(verses.list[verse - 1], visible = hide == Hide.NONE)
        Text(stringResource(R.string.memo_steps), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Écoute du seul verset quand on connaît ses limites dans l'enregistrement, sinon de la sourate entière. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VerseListening(quran: Quran, surah: Surah, verse: Int) {
    val app = LocalContext.current.rafiq
    val clip = quran.clips(surah.id)?.get(verse - 1)
    val state = if (clip == null) null else remember(surah.id) { app.quranFiles.state(surah.track) } as? AudioState.Ready
    if (clip == null || state == null) {
        Small(stringResource(R.string.memo_whole_audio))
        ListenButtons(surah.track, surah.name)
        return
    }
    val playback = app.playback
    var times by rememberSaveable { mutableIntStateOf(3) }
    val title = stringResource(R.string.plan_place, surah.name, verse)
    val id = playback.clipId(state.uri, verse, times)
    val playing = playback.current == id && playback.playing
    DisposableEffect(id) { onDispose { playback.stop(id) } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button({ playback.toggleClip(id, title, clip, times) }) {
            if (playing) Icon(painterResource(R.drawable.ic_pause), null) else Icon(Icons.Default.PlayArrow, null)
            Text(stringResource(if (playing) R.string.pause else R.string.memo_listen), Modifier.padding(start = 8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 3, 10).forEach { n -> FilterChip(times == n, { times = n }, { Text(pluralStringResource(R.plurals.times, n, n)) }) }
            SpeedButton()
        }
        if (playback.current == id && playback.failed) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Recite(
    quran: Quran, surah: Surah, count: Int, memo: Memo, today: LocalDate, modifier: Modifier,
    onContinue: () -> Unit, onAgain: () -> Unit, onRecall: (Recall) -> Unit,
) {
    val verses = remember(surah.id) { quran.verses(surah.id) }
    val whole = count == surah.verseCount
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    LaunchedEffect(shown) { if (shown > 1) list.animateScrollToItem(shown) }
    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp), list) {
            item {
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (whole) stringResource(R.string.memo_recite_all) else stringResource(R.string.memo_recite, count),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(stringResource(R.string.memo_recite_d), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    verses.basmala?.let { Basmala(it) }
                }
            }
            itemsIndexed(verses.list.take(count)) { i, text ->
                HiddenVerse(text, i + 1, if (i < shown) Hide.NONE else Hide.ALL) { shown = i + 1 }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                Modifier.fillMaxWidth().then(Modifier.navigationBarsPadding()).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    shown < count -> Button({ shown++ }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.memo_show_next)) }
                    !whole -> Button(onContinue, Modifier.fillMaxWidth()) { Text(stringResource(R.string.memo_next_verse)) }
                    else -> {
                        Text(stringResource(R.string.memo_how), style = MaterialTheme.typography.titleMedium)
                        RecallButton(R.string.memo_good, memo, Recall.GOOD, today, onRecall)
                        RecallButton(R.string.memo_hesitant, memo, Recall.HESITANT, today, onRecall)
                        RecallButton(R.string.memo_again, memo, Recall.AGAIN, today, onRecall)
                    }
                }
                TextButton(onAgain, Modifier.fillMaxWidth()) {
                    Text(if (whole) stringResource(R.string.memo_relearn) else stringResource(R.string.memo_back_to, count))
                }
            }
        }
    }
}

@Composable
private fun RecallButton(label: Int, memo: Memo, recall: Recall, today: LocalDate, onRecall: (Recall) -> Unit) {
    val days = ((memo.recited(recall, today).review ?: today).toEpochDay() - today.toEpochDay()).toInt()
    OutlinedButton({ onRecall(recall) }, Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.weight(1f))
            Small(pluralStringResource(R.plurals.memo_in_days, days, days))
        }
    }
}

@Composable
private fun Basmala(text: String) =
    Text(text, Modifier.fillMaxWidth().padding(vertical = 8.dp), style = arabic.copy(textAlign = TextAlign.Center))

/** Le texte reste entier : seuls des mots sont masqués à l'écran, et un toucher les montre. */
@Composable
private fun HiddenVerse(verse: String, number: Int, hide: Hide, onShow: () -> Unit) {
    val cover = MaterialTheme.colorScheme.surfaceContainerHighest
    val description = stringResource(R.string.memo_hidden_verse, number)
    Text(
        remember(verse, number, hide, cover) { masked(verseText(verse, number), hide, cover) },
        Modifier.fillMaxWidth().then(
            if (hide == Hide.NONE) Modifier
            else Modifier.clickable(onClick = onShow).clearAndSetSemantics {
                contentDescription = description
                onClick { onShow(); true }
            },
        ).padding(vertical = 6.dp),
        style = arabic,
    )
}

private val word = Regex("[^ \u00A0]+")

private fun masked(text: String, hide: Hide, cover: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    if (hide == Hide.NONE) return@buildAnnotatedString
    // Le dernier « mot » est le numéro du verset ; un signe de pause isolé suit le mot qui le précède.
    var rank = -1
    word.findAll(text).toList().dropLast(1).forEach { m ->
        if (m.value.any { it.isLetter() }) rank++
        if (hide == Hide.ALL || rank % 2 == 1) addStyle(SpanStyle(Color.Transparent, background = cover), m.range.first, m.range.last + 1)
    }
}
