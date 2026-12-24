package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.rafiq.R
import app.rafiq.audio.Speech
import app.rafiq.data.Invocations
import app.rafiq.data.Recitation
import app.rafiq.data.Tasbih
import app.rafiq.domain.Memo
import app.rafiq.domain.memorizable
import app.rafiq.rafiq
import java.time.LocalDate

/** [due] : invocations à réviser aujourd'hui. [open] ouvre l'apprentissage d'un texte, ou la liste avec null. */
class Learn(val due: Int, val open: (String?) -> Unit)

val LocalLearn = staticCompositionLocalOf { Learn(0) {} }

// --- Écoute

/** Le récitateur pour le Coran, la voix du téléphone pour le reste. */
@Composable
fun RecitationSound(r: Recitation) {
    val track = r.track
    val place = r.place
    when {
        track != null -> ListenButtons(track, r.title)
        place != null -> ListenVerses(place, r.lastVerse!!)
        !r.isQuran -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeakButton(r.arabic, r.id)
                SpeedButton()
            }
            SpeechNote(r.id)
        }
    }
}

/** [id] désigne ce qui est lu : le [SpokenText] du même nom surligne le mot en cours. */
@Composable
private fun SpeakButton(text: String, id: String, times: Int = 1, label: Int = R.string.listen) {
    val app = LocalContext.current.rafiq
    val speaking = app.speech.current == id
    StopSpeech(id)
    Button({ app.playback.pause(); app.speech.toggle(id, text, times, app.playback.speed) }) {
        if (speaking) Icon(painterResource(R.drawable.ic_pause), null) else Icon(Icons.Default.PlayArrow, null)
        Text(stringResource(if (speaking) R.string.voice_stop else label), Modifier.padding(start = 8.dp))
    }
}

/** La même écoute, en petit, pour le tasbih. */
@Composable
fun SpeakIcon(r: Recitation) {
    val app = LocalContext.current.rafiq
    val speaking = app.speech.current == r.id
    StopSpeech(r.id)
    TextButton({ app.playback.pause(); app.speech.toggle(r.id, r.arabic, 1, app.playback.speed) }) {
        if (speaking) Icon(painterResource(R.drawable.ic_pause), null) else Icon(Icons.Default.PlayArrow, null)
        Text(stringResource(if (speaking) R.string.voice_stop else R.string.learn_phone_voice), Modifier.padding(start = 6.dp))
    }
    SpeechProblem(r.id)
}

@Composable
private fun StopSpeech(id: String) {
    val app = LocalContext.current.rafiq
    DisposableEffect(id) { onDispose { if (app.speech.current == id) app.speech.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { app.speech.stop() }
    // Un récitateur et la voix du téléphone ne parlent pas ensemble.
    LaunchedEffect(app.playback.playing) { if (app.playback.playing) app.speech.stop() }
}

@Composable
private fun SpeechNote(id: String) {
    SpeechProblem(id)
    Small(stringResource(R.string.learn_voice_note))
}

@Composable
private fun SpeechProblem(id: String) {
    val speech = LocalContext.current.rafiq.speech
    if (speech.asked != id) return
    when (speech.problem) {
        null -> Unit
        Speech.Problem.FAILED -> Text(stringResource(R.string.learn_voice_failed), color = MaterialTheme.colorScheme.error)
        Speech.Problem.NO_ARABIC -> Column {
            Text(stringResource(R.string.learn_no_arabic))
            TextButton(speech::install) { Text(stringResource(R.string.learn_install)) }
        }
    }
}

/** Texte arabe où le mot en train d'être dit est surligné. */
@Composable
fun SpokenText(text: String, id: String) {
    val speech = LocalContext.current.rafiq.speech
    val at = if (speech.current == id) speech.spoken else -1
    val scheme = MaterialTheme.colorScheme
    Text(
        remember(text, at, scheme) {
            buildAnnotatedString {
                append(text)
                Regex("\\S+").findAll(text).firstOrNull { at in it.range }?.let {
                    addStyle(SpanStyle(scheme.onPrimary, background = scheme.primary), it.range.first, it.range.last + 1)
                }
            }
        },
        Modifier.fillMaxWidth(), style = arabic,
    )
}

@Composable
internal fun Phonetic(text: String, hide: Hide = Hide.NONE) {
    val cover = MaterialTheme.colorScheme.surfaceContainerHighest
    Text(masked(text, hide, cover, numbered = false), style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic))
}

@Composable
fun LearnButton(r: Recitation) {
    if (r.surah != null && r.surah !in memorizable) return
    val learn = LocalLearn.current
    OutlinedButton({ learn.open(r.id) }, Modifier.fillMaxWidth()) {
        Icon(painterResource(R.drawable.ic_school), null)
        Text(stringResource(R.string.learn_by_heart), Modifier.padding(start = 8.dp))
    }
}

// --- Apprentissage

/** [start] : texte à ouvrir, vide pour la liste. Une sourate garde son propre apprentissage. */
@Composable
fun LearnScreen(
    start: String, memos: Map<String, Memo>, surahs: Memos, today: LocalDate,
    onSave: (String, Memo) -> Unit, onForget: (String) -> Unit, onSaveSurah: (Memo) -> Unit, onForgetSurah: (Int) -> Unit, onBack: () -> Unit,
) {
    val context = LocalContext.current
    val content = remember { LearnContent.load(context) }
    var open by rememberSaveable { mutableStateOf(start) }
    // Ouvert depuis un écran, le retour y ramène ; depuis la liste, il ramène à la liste.
    val close = { if (start.isEmpty()) open = "" else onBack() }
    val text = content.texts[open]
    when {
        text == null -> LearnList(content, memos, today, { open = it }, onBack)
        text.surah != null -> MemorizeScreen(text.surah, surahs, today, onSaveSurah, onForgetSurah, onBack)
        else -> key(open) {
            MemoFlow(
                text.title, Wording.INVOCATION, remember(text) { text.phrases.map { it.words } }, memos[text.id] ?: Memo(0), today,
                { onSave(text.id, it) }, { onForget(text.id); close() }, close, fatiha = true, under = text.phrases.map { it.phonetic },
            ) { part, modifier -> LearnPart(text, part, modifier) }
        }
    }
}

/** Tout ce qui peut s'apprendre, rangé comme dans les autres écrans ; un texte n'y est qu'une fois. */
private class LearnContent(val texts: Map<String, Recitation>, val groups: List<Pair<String, List<Recitation>>>) {
    companion object {
        fun load(context: android.content.Context): LearnContent {
            val tasbih = Tasbih.load(context)
            val sets = Invocations.load(context).sets.map { set -> set.title to set.items.map { it.text } } +
                tasbih.groups.map { g -> g.title to g.items.flatMap { d -> d.steps.mapNotNull { it.text } } } +
                (context.getString(R.string.learn_other) to tasbih.texts.values.toList())
            val seen = mutableSetOf<String>()
            // Les sourates s'apprennent dans l'onglet Coran.
            val groups = sets.map { (title, texts) -> title to texts.filter { it.surah == null && seen.add(it.id) } }
            return LearnContent(tasbih.texts, groups.filter { it.second.isNotEmpty() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearnList(content: LearnContent, memos: Map<String, Memo>, today: LocalDate, onOpen: (String) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val mine = memos.filterKeys { it in content.texts }.toList().sortedBy { it.second.review }
    val due = mine.filter { it.second.isDue(today) }
    val learning = mine.filter { it.second.review == null }
    val known = mine.filter { it.second.review != null && !it.second.isDue(today) }
    fun texts(rows: List<Pair<String, Memo>>) = rows.map { content.texts.getValue(it.first) }
    Scaffold(
        topBar = {
            TopAppBar({ Text(stringResource(R.string.learn_title)) }, navigationIcon = {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            })
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
            item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.learn_intro))
                    Small(stringResource(R.string.learn_voice_note))
                }
            }
            section("à réviser", { stringResource(R.string.memo_due) }, texts(due), onOpen) { stringResource(R.string.learn_due_d) }
            section("en cours", { stringResource(R.string.memo_learning) }, texts(learning), onOpen) {
                stringResource(R.string.learn_progress, memos.getValue(it.id).verses, it.phrases.size)
            }
            section("apprises", { stringResource(R.string.memo_known) }, texts(known), onOpen) {
                stringResource(R.string.memo_next, formatDate(memos.getValue(it.id).review!!))
            }
            content.groups.forEach { (title, texts) ->
                section("groupe $title", { title }, texts.filter { it.id !in memos }, onOpen) { if (it.phrases.size > 1) it.phrases[0].phonetic.trimEnd(',', '.') + "…" else it.phonetic }
            }
        }
    }
}

private fun LazyListScope.section(
    key: String, title: @Composable () -> String, texts: List<Recitation>, onOpen: (String) -> Unit, summary: @Composable (Recitation) -> String,
) {
    if (texts.isEmpty()) return
    item(key) { SectionTitle(title(), Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp)) }
    items(texts, { it.id }) { NavRow(it.title, summary(it)) { onOpen(it.id) } }
}

/** Un morceau : l'écouter, le répéter, le dire au micro, le cacher. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnPart(r: Recitation, part: Int, modifier: Modifier) {
    val phrase = r.phrases[part - 1]
    var hide by rememberSaveable { mutableStateOf(Hide.NONE) }
    val id = "${r.id}-$part"
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (r.phrases.size > 1) {
            LinearProgressIndicator({ part / r.phrases.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {})
            Text(stringResource(R.string.learn_part, part, r.phrases.size), style = MaterialTheme.typography.titleMedium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Hide.entries.forEach { FilterChip(hide == it, { hide = it }, { Text(stringResource(it.label)) }) }
        }
        Panel {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hide == Hide.NONE) SpokenText(phrase.arabic, id) else HiddenVerse(phrase.arabic, null, hide) { hide = Hide.NONE }
                Phonetic(phrase.phonetic, hide)
            }
        }
        PartSound(r, phrase.arabic, id)
        Practice(phrase.words, visible = hide == Hide.NONE, hint = R.string.learn_word_hint, limits = if (r.isQuran) R.string.voice_limits else R.string.learn_limits)
        Panel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.learn_meaning), style = MaterialTheme.typography.titleMedium)
                Text(r.meaning)
                r.footnotes?.let { Footnotes(it) }
                r.note?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Small(r.source)
            }
        }
        Text(stringResource(R.string.memo_steps), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Un passage du Coran s'écoute en entier, par son récitateur ; une invocation, morceau par morceau. */
@Composable
private fun PartSound(r: Recitation, text: String, id: String) {
    var times by rememberSaveable { mutableIntStateOf(3) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (r.isQuran) {
            if (r.phrases.size > 1) Small(stringResource(R.string.learn_whole_verse))
            val place = r.place
            r.track?.let { ListenButtons(it, r.title) }
            if (r.track == null && place != null) {
                ListenVerses(place, r.lastVerse!!, times)
                TimesChips(times) { times = it }
            }
        } else {
            SpeakButton(text, id, times, R.string.learn_listen)
            TimesChips(times) { times = it }
            SpeechNote(id)
        }
    }
}
