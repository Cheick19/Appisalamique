package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.audio.AudioState
import app.rafiq.audio.Recital
import app.rafiq.audio.Voice.Step
import app.rafiq.data.Quran
import app.rafiq.data.Surah
import app.rafiq.domain.Memo
import app.rafiq.domain.Recall
import app.rafiq.domain.memorizable
import app.rafiq.rafiq
import java.time.LocalDate

typealias Memos = Map<Int, Memo>

fun Memos.due(today: LocalDate) = values.filter { it.isDue(today) }.sortedBy { it.review }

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

@Composable
private fun MemoSurah(
    quran: Quran, surah: Surah, memo: Memo, today: LocalDate, onSave: (Memo) -> Unit, onForget: () -> Unit, onBack: () -> Unit,
) {
    val playback = LocalContext.current.rafiq.playback
    DisposableEffect(surah.id) { onDispose { playback.stopAll(surah.track.id) } }
    val verses = remember(surah.id) { quran.verses(surah.id) }
    MemoFlow(surah.name, Wording.SURAH, verses.list, memo, today, onSave, onForget, onBack, basmala = verses.basmala, fatiha = surah.id == 1) { verse, modifier ->
        LearnVerse(quran, surah, verse, modifier)
    }
}

/** Les mots de l'écran, selon qu'on apprend une sourate ou une invocation. */
internal enum class Wording(
    @StringRes val forget: Int, @StringRes val next: Int, @StringRes val recite: Int, @StringRes val reciteAll: Int,
    @StringRes val how: Int, @StringRes val showNext: Int, @StringRes val backTo: Int, @StringRes val again: Int,
) {
    SURAH(
        R.string.memo_forget, R.string.memo_next_verse, R.string.memo_recite, R.string.memo_recite_all,
        R.string.memo_recite_d, R.string.memo_show_next, R.string.memo_back_to, R.string.memo_relearn,
    ),
    INVOCATION(
        R.string.learn_forget, R.string.learn_next, R.string.learn_recite, R.string.learn_recite_all,
        R.string.learn_recite_d, R.string.learn_show_next, R.string.learn_back_to, R.string.learn_again,
    ),
}

/**
 * Apprendre [lines] l'une après l'autre avec [learn], relier chaque nouvelle aux précédentes, puis réviser l'ensemble.
 * [under] : phonétique de chaque ligne, s'il y en a une.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MemoFlow(
    title: String, wording: Wording, lines: List<String>, memo: Memo, today: LocalDate, onSave: (Memo) -> Unit, onForget: () -> Unit,
    onBack: () -> Unit, basmala: String? = null, fatiha: Boolean = false, under: List<String>? = null, learn: @Composable (Int, Modifier) -> Unit,
) {
    val total = lines.size
    val whole = memo.verses >= total
    var verse by rememberSaveable { mutableIntStateOf(if (whole) 1 else memo.verses + 1) }
    // Nombre de versets à réciter d'affilée ; 0 : on apprend le verset affiché.
    var reciting by rememberSaveable { mutableIntStateOf(if (whole) total else 0) }
    var forgetting by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    if (forgetting) AlertDialog(
        onDismissRequest = { forgetting = false },
        title = { Text(stringResource(wording.forget)) },
        text = { Text(stringResource(R.string.memo_forget_d, title)) },
        confirmButton = { TextButton(onForget) { Text(stringResource(R.string.memo_forget_yes)) } },
        dismissButton = { TextButton({ forgetting = false }) { Text(stringResource(R.string.cancel)) } },
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    if (memo.verses > 0) IconButton({ forgetting = true }) { Icon(Icons.Default.Delete, stringResource(wording.forget)) }
                },
            )
        },
        bottomBar = {
            if (reciting == 0) PagerButtons(
                previous = if (verse > 1) ({ verse-- }) else null,
                label = stringResource(if (verse > memo.verses) R.string.memo_know else wording.next),
            ) {
                val new = verse > memo.verses
                onSave(memo.learned(verse, total, today))
                when {
                    verse == total -> reciting = verse
                    // Relier chaque nouveau verset aux précédents.
                    new && verse > 1 -> reciting = verse
                    else -> verse++
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        if (reciting == 0) key(verse) { learn(verse, modifier) }
        else key(reciting) {
            Recite(
                wording, lines, basmala, fatiha, under, reciting, memo, today, modifier,
                onContinue = { reciting = 0; verse++ },
                onAgain = { reciting = 0; if (whole) verse = 1 },
                onRecall = { onSave(memo.recited(it, today)); onBack() },
            )
        }
    }
}

internal enum class Hide(val label: Int) { NONE(R.string.memo_see), HALF(R.string.memo_half), ALL(R.string.memo_hidden) }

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
    var times by rememberSaveable { mutableIntStateOf(3) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ClipButton(state.uri, stringResource(R.string.plan_place, surah.name, verse), verse, clip, times)
        TimesChips(times) { times = it }
    }
}

/** Nombre de répétitions et vitesse. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimesChips(times: Int, onTimes: (Int) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf(1, 3, 10).forEach { n -> FilterChip(times == n, { onTimes(n) }, { Text(pluralStringResource(R.plurals.times, n, n)) }) }
    SpeedButton()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recite(
    wording: Wording, lines: List<String>, basmala: String?, fatiha: Boolean, under: List<String>?, count: Int, memo: Memo, today: LocalDate, modifier: Modifier,
    onContinue: () -> Unit, onAgain: () -> Unit, onRecall: (Recall) -> Unit,
) {
    val whole = count == lines.size
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val recital = remember(lines, count) { Recital(lines.take(count), fatiha) }
    var marks by rememberSaveable { mutableStateOf(recital.nothing) }
    val microphone = rememberMicrophone()
    val voice = microphone.voice
    // Pendant qu'on parle, les mots se découvrent déjà ; ils comptent quand le téléphone a fini d'écouter.
    var live by remember { mutableStateOf<String?>(null) }
    val progress = live.takeIf { voice.step != Step.IDLE } ?: marks
    val current = recital.versesDone(progress).coerceAtMost(count - 1)
    val listening = voice.step != Step.IDLE
    if (listening) KeepScreenOn()
    LaunchedEffect(shown) { if (shown > 1) list.animateScrollToItem(shown) }
    LaunchedEffect(current, listening) { if (listening && current > 0) list.animateScrollToItem(current) }

    fun recite() = microphone.use(service = true) {
        if (recital.complete(marks)) { marks = recital.nothing; shown = 0 }
        live = null
        voice.listen(
            onPartial = { live = recital.hear(marks, it) },
            again = { !recital.complete(marks) },
        ) {
            marks = recital.hear(marks, it)
            live = null
            shown = maxOf(shown, recital.versesDone(marks))
        }
    }
    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).padding(horizontal = 20.dp), list) {
            item {
                Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (whole) stringResource(wording.reciteAll) else stringResource(wording.recite, count),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(stringResource(wording.how), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Small(stringResource(R.string.voice_limits_short))
                    basmala?.let { Basmala(it) }
                }
            }
            itemsIndexed(lines.take(count)) { i, text ->
                val said = progress.substring(recital.starts[i], recital.starts[i + 1])
                val number = (i + 1).takeIf { wording == Wording.SURAH }
                if (said.all { it == '?' }) HiddenVerse(text, number, if (i < shown) Hide.NONE else Hide.ALL) { shown = i + 1 }
                else RecitedVerse(text, number, said, i < shown)
                if (i < shown) under?.let { Phonetic(it[i]) }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                Modifier.fillMaxWidth().then(Modifier.navigationBarsPadding()).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RecitalStatus(microphone, marks)
                when {
                    voice.step == Step.LISTENING -> Button(voice::finishListening, Modifier.fillMaxWidth()) { Text(stringResource(R.string.voice_stop_mic)) }
                    listening -> Button(voice::stop, Modifier.fillMaxWidth()) { Text(stringResource(R.string.voice_stop_mic)) }
                    shown < count -> {
                        MicButton(if ('1' in marks || '0' in marks) R.string.voice_continue else R.string.voice_recite, ::recite)
                        OutlinedButton({ shown++ }, Modifier.fillMaxWidth()) { Text(stringResource(wording.showNext)) }
                    }
                    !whole -> Button(onContinue, Modifier.fillMaxWidth()) { Text(stringResource(wording.next)) }
                    else -> {
                        Text(stringResource(R.string.memo_how), style = MaterialTheme.typography.titleMedium)
                        RecallButton(R.string.memo_good, memo, Recall.GOOD, today, onRecall)
                        RecallButton(R.string.memo_hesitant, memo, Recall.HESITANT, today, onRecall)
                        RecallButton(R.string.memo_again, memo, Recall.AGAIN, today, onRecall)
                    }
                }
                if (!listening) FlowRow(Modifier.fillMaxWidth(), Arrangement.Center) {
                    TextButton(onAgain) {
                        Text(if (whole) stringResource(wording.again) else stringResource(wording.backTo, count))
                    }
                    if (marks != recital.nothing || shown == count) TextButton({ marks = recital.nothing; shown = 0; recite() }) {
                        Text(stringResource(R.string.voice_restart))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecitalStatus(microphone: Microphone, marks: String) {
    val voice = microphone.voice
    val good = marks.count { it == '1' }
    val again = marks.count { it == '0' }
    val status = when {
        voice.step == Step.LISTENING -> stringResource(R.string.voice_listening)
        voice.step == Step.CHECKING -> stringResource(R.string.voice_wait)
        microphone.refused -> stringResource(R.string.voice_refused)
        voice.problem != null -> stringResource(voice.problem!!)
        again > 0 -> stringResource(R.string.voice_recital_again, good, good + again)
        good == marks.length -> stringResource(R.string.voice_all)
        good > 0 -> stringResource(R.string.voice_recital_good, good)
        else -> return
    }
    Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
    if (microphone.refused) MicrophoneSettings()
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
internal fun HiddenVerse(verse: String, number: Int?, hide: Hide, onShow: () -> Unit) {
    val cover = MaterialTheme.colorScheme.surfaceContainerHighest
    val description = if (number == null) stringResource(R.string.learn_hidden) else stringResource(R.string.memo_hidden_verse, number)
    Text(
        remember(verse, number, hide, cover) { masked(number?.let { verseText(verse, it) } ?: verse, hide, cover, numbered = number != null) },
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

/** Verset récité au micro : [said] a un signe par mot, comme dans [Recital]. */
@Composable
private fun RecitedVerse(verse: String, number: Int?, said: String, shown: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val missed = said.count { it == '0' }
    val good = said.count { it == '1' }
    val description = if (number == null) stringResource(R.string.learn_state, good, said.length) else stringResource(R.string.voice_verse_state, number, good, said.length)
    Text(
        buildAnnotatedString {
            val text = number?.let { verseText(verse, it) } ?: verse
            append(text)
            var rank = -1
            word.findAll(text).toList().dropLast(if (number == null) 0 else 1).forEach { m ->
                if (m.value.any { it.isLetter() }) rank++
                val style = when (said[rank.coerceAtLeast(0)]) {
                    '0' -> SpanStyle(scheme.onErrorContainer, background = scheme.errorContainer)
                    '?' -> if (shown) null else SpanStyle(Color.Transparent, background = scheme.surfaceContainerHighest)
                    else -> null
                }
                style?.let { addStyle(it, m.range.first, m.range.last + 1) }
            }
        },
        Modifier.fillMaxWidth().then(if (missed == 0 && '?' !in said) Modifier else Modifier.semantics { stateDescription = description })
            .padding(vertical = 6.dp),
        style = arabic,
    )
}

private val word = Regex("[^ \u00A0]+")

internal fun masked(text: String, hide: Hide, cover: Color, numbered: Boolean): AnnotatedString = buildAnnotatedString {
    append(text)
    if (hide == Hide.NONE) return@buildAnnotatedString
    // S'il est [numbered], le dernier « mot » est le numéro du verset ; un signe de pause isolé suit le mot qui le précède.
    var rank = -1
    word.findAll(text).toList().dropLast(if (numbered) 1 else 0).forEach { m ->
        if (m.value.any { it.isLetter() }) rank++
        if (hide == Hide.ALL || rank % 2 == 1) addStyle(SpanStyle(Color.Transparent, background = cover), m.range.first, m.range.last + 1)
    }
}
