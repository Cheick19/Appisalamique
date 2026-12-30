package app.rafiq.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rafiq.R
import app.rafiq.audio.AudioState
import app.rafiq.audio.Timings
import app.rafiq.data.Quran
import app.rafiq.data.Surah
import app.rafiq.data.Track
import app.rafiq.data.VersePlace
import app.rafiq.rafiq
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun rememberQuran(): Quran? {
    val context = LocalContext.current
    return produceState(Quran.loaded) { value = Quran.load(context) }.value
}

/** Lettres seules, sans accents : « baqara » retrouve « Al-Baqarah ». */
private fun String.simple() =
    Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD).filter { it.isLetterOrDigit() }

private fun List<Surah>.matching(query: String): List<Surah> {
    val q = query.simple()
    if (q.isEmpty()) return this
    val number = q.toIntOrNull()
    return if (number != null) filter { it.id == number }
    else filter { s -> listOf(s.name, s.meaning, s.arabic).any { q in it.simple() } }
}

@Composable
fun QuranScreen(lastRead: Pair<Int, Int>?, onOpen: (Int, Int) -> Unit, onMemorize: () -> Unit, readingPlan: @Composable () -> Unit) {
    val quran = rememberQuran() ?: return
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query) { quran.surahs.matching(query) }

    val list = rememberLazyListState()
    fun search(text: String) { query = text; list.requestScrollToItem(0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SectionTitle(stringResource(R.string.tab_quran), Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp))
        OutlinedTextField(
            query, ::search, Modifier.fillMaxWidth().padding(bottom = 12.dp), singleLine = true,
            label = { Text(stringResource(R.string.quran_search)) }, leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = if (query.isEmpty()) null else ({
                IconButton({ search("") }) { Icon(Icons.Default.Clear, stringResource(R.string.search_clear)) }
            }),
        )
        LazyColumn(state = list) {
            if (query.isBlank() && lastRead != null) item {
                val (id, verse) = lastRead
                EntryCard(
                    painterResource(R.drawable.ic_book), stringResource(R.string.quran_resume),
                    stringResource(R.string.quran_place, quran.surah(id).name, verse),
                ) { onOpen(id, verse) }
            }
            if (query.isBlank()) item {
                Box(Modifier.padding(top = 12.dp)) {
                    EntryCard(painterResource(R.drawable.ic_school), stringResource(R.string.memo_title), stringResource(R.string.memo_summary), onMemorize)
                }
            }
            if (query.isBlank()) item { Box(Modifier.padding(vertical = 12.dp)) { readingPlan() } }
            if (found.isEmpty()) item { Text(stringResource(R.string.quran_none), Modifier.padding(4.dp)) }
            items(found, key = { it.id }) { SurahRow(it) { onOpen(it.id, 1) } }
            item { Credits() }
        }
    }
}

@Composable
private fun SurahRow(surah: Surah, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 4.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(
        surah.id.toString(), Modifier.widthIn(min = 32.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary,
    )
    Column(Modifier.weight(1f)) {
        Text(surah.name, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.quran_summary, surah.meaning, surah.verseCount),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(surah.arabic, style = arabic.copy(fontSize = 22.sp, lineHeight = 40.sp), color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Credits() = Column(Modifier.padding(horizontal = 4.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Small(stringResource(R.string.quran_credits))
    SourceLink(R.string.quran_tanzil_link, "https://tanzil.net")
    SourceLink(R.string.quran_enc_link, "https://quranenc.com/fr/browse/french_rashid")
}

@Composable
private fun SourceLink(@StringRes label: Int, url: String) {
    val text = stringResource(label)
    Text(
        buildAnnotatedString { withLink(LinkAnnotation.Url(url)) { append(text) } },
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
    )
}

/** Notes du traducteur, repliées pour ne pas couper la lecture. */
@Composable
fun Footnotes(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton({ open = !open }) { Text(stringResource(if (open) R.string.notes_hide else R.string.notes_show)) }
    if (open) Text(
        text, Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val ARABIC_ZERO = '٠'

private fun verseMark(n: Int) = "\u00A0\uFD3F" + n.toString().map { ARABIC_ZERO + (it - '0') }.joinToString("") + "\uFD3E"

/** Tanzil sépare les signes de pause par une espace : on empêche seulement la ligne de se couper à cet endroit. */
private val pauseSpace = Regex(" (?=[\u06D6-\u06DC\u06E9])")

/** Un verset suivi de son numéro. */
internal fun verseText(verse: String, n: Int) = verse.replace(pauseSpace, "\u00A0") + verseMark(n)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahScreen(
    id: Int, startVerse: Int, french: Boolean, onFrench: (Boolean) -> Unit, onRead: (Int, Int) -> Unit, onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val quran = rememberQuran() ?: return
    val surah = quran.surah(id)
    val verses = remember(id) { quran.verses(id) }
    val meanings = quran.meanings(id)
    val list = rememberLazyListState(startVerse - 1)
    // Verset marqué : touché par le lecteur, ou dernier verset entendu.
    var marked by rememberSaveable(id) { mutableIntStateOf(if (startVerse > 1) startVerse else 0) }
    val audio = rememberAudio(surah.track)
    val ready = audio.state as? AudioState.Ready
    val app = LocalContext.current.rafiq
    var searching by remember { mutableStateOf(false) }
    val timings by produceState<Timings?>(null, id, ready?.uri) {
        if (ready == null) { value = null; return@produceState }
        searching = true
        value = withContext(Dispatchers.IO) { app.verseTimings.of(quran, id, ready) }
        searching = false
    }
    val playback = app.playback
    val listening = ready != null && playback.current == ready.uri
    LaunchedEffect(listening, timings) {
        val known = timings ?: return@LaunchedEffect
        while (listening) {
            val now = if (playback.duration > 0) known.verseAt(playback.position) else 0
            if (now > 0 && now != marked) {
                // Suit la récitation, sauf si le lecteur est parti voir un autre passage.
                val follow = marked == 0 || list.layoutInfo.visibleItemsInfo.any { it.index == marked - 1 }
                marked = now
                if (follow && !list.isScrollInProgress && !list.showsWhole(now - 1)) list.animateScrollToItem(now - 1)
            }
            delay(150)
        }
    }
    DisposableEffect(id) {
        onDispose {
            val seen = list.layoutInfo.visibleItemsInfo.any { it.index == marked - 1 }
            onRead(id, if (seen) marked else list.firstVisibleItemIndex + 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(surah.name)
                        Text(
                            stringResource(R.string.quran_summary, surah.meaning, surah.verseCount),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
                actions = {
                    FilterChip(french, { onFrench(!french) }, { Text(stringResource(R.string.french)) }, Modifier.padding(end = 12.dp))
                },
            )
        },
        bottomBar = { AudioBar(surah, audio, timings, searching, marked) },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), list) {
            itemsIndexed(verses.list) { i, verse ->
                if (i == 0) Small(stringResource(R.string.verse_mark_hint), Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                Column(
                    Modifier.padding(horizontal = 8.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (marked == i + 1) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable(onClickLabel = stringResource(R.string.verse_mark)) {
                            marked = i + 1
                            if (listening) timings?.let { playback.seekTo(it.verses[i].first) }
                        }
                        .semantics { selected = marked == i + 1 }
                        .padding(horizontal = 12.dp),
                ) {
                    if (i == 0) verses.basmala?.let {
                        Text(it, Modifier.fillMaxWidth().padding(vertical = 8.dp), style = arabic.copy(textAlign = TextAlign.Center))
                    }
                    Text(verse.replace(pauseSpace, "\u00A0") + verseMark(i + 1), Modifier.fillMaxWidth().padding(vertical = 6.dp), style = arabic)
                    if (french) {
                        val meaning = meanings[i]
                        Text("${i + 1}. ${meaning.text}", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodyLarge)
                        meaning.notes?.let { Footnotes(it) }
                    }
                    if (i < verses.list.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

private fun LazyListState.showsWhole(index: Int) = layoutInfo.visibleItemsInfo.any {
    it.index == index && it.offset >= layoutInfo.viewportStartOffset && it.offset + it.size <= layoutInfo.viewportEndOffset
}

/** État d'une récitation ; [refresh] le relit sans attendre après une action. */
private class AudioFile(val state: AudioState?, val refresh: () -> Unit)

@Composable
private fun rememberAudio(track: Track): AudioFile {
    val files = LocalContext.current.rafiq.quranFiles
    var turn by remember { mutableIntStateOf(0) }
    val state by produceState<AudioState?>(null, track, turn) {
        do {
            value = withContext(Dispatchers.IO) { files.state(track) }
            delay(700)
        } while (value is AudioState.Loading)
    }
    return AudioFile(state) { turn++ }
}

@Composable
private fun AudioBar(surah: Surah, audio: AudioFile, timings: Timings?, searching: Boolean, marked: Int) {
    val track = surah.track
    val app = LocalContext.current.rafiq

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            val state = audio.state
            if (state is AudioState.Ready) {
                if (searching && !state.bundled) Small(stringResource(R.string.timing_searching))
                else if (timings?.exact == false) Small(stringResource(R.string.timing_near))
                Player(state.uri, surah.name, { if (marked > 1) timings?.verses?.get(marked - 1)?.first ?: 0 else 0 }) {
                    if (!state.bundled) IconButton({ app.playback.stop(state.uri); app.quranFiles.remove(track); audio.refresh() }) {
                        Icon(Icons.Default.Delete, stringResource(R.string.audio_delete))
                    }
                }
            } else {
                DownloadPrompt(track, surah.name, audio)
            }
        }
    }
}

/** Ce qui remplace le lecteur tant que la récitation n'est pas sur le téléphone. */
@Composable
private fun DownloadPrompt(track: Track, title: String, audio: AudioFile) {
    val files = LocalContext.current.rafiq.quranFiles
    var refused by remember { mutableStateOf(false) }
    when (val state = audio.state) {
        null, is AudioState.Ready -> Unit
        is AudioState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.audio_loading))
                if (state.progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator({ state.progress }, Modifier.fillMaxWidth(), drawStopIndicator = {})
            }
            TextButton({ files.remove(track); audio.refresh() }) { Text(stringResource(R.string.audio_cancel)) }
        }
        is AudioState.Missing -> {
            if (state.failed || refused) {
                Text(stringResource(R.string.audio_failed), Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error)
            }
            Button({ refused = !files.download(track, title); audio.refresh() }, Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_download), null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.audio_download, track.megabytes))
            }
        }
        AudioState.Unavailable -> Text(stringResource(R.string.audio_unavailable), Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun Player(uri: String, title: String, from: () -> Long, extra: @Composable () -> Unit) {
    val playback = LocalContext.current.rafiq.playback
    val active = playback.current == uri
    val playing = active && playback.playing
    var position by remember(uri) { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val duration = if (active) playback.duration else 0L
    LaunchedEffect(active, playing, dragging) {
        while (active && !dragging) {
            position = playback.position.toFloat()
            delay(500)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledIconButton({ playback.toggle(uri, title, from()) }) { PlayIcon(playing) }
        Slider(
            position.coerceIn(0f, maxOf(duration, 1L).toFloat()), { dragging = true; position = it },
            Modifier.weight(1f).padding(start = 12.dp), enabled = duration > 0,
            onValueChangeFinished = { playback.seekTo(position.toLong()); dragging = false },
            valueRange = 0f..maxOf(duration, 1L).toFloat(),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Small(
            if (duration > 0) DateUtils.formatElapsedTime(position.toLong() / 1000) + " / " + DateUtils.formatElapsedTime(duration / 1000) else "",
            Modifier.weight(1f).padding(start = 4.dp),
        )
        SpeedButton()
        RepeatButton()
        extra()
    }
    if (active && playback.failed) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun PlayIcon(playing: Boolean) =
    if (playing) Icon(painterResource(R.drawable.ic_pause), stringResource(R.string.pause))
    else Icon(Icons.Default.PlayArrow, stringResource(R.string.listen))

private val speeds = listOf(.5f, .75f, 1f, 1.25f, 1.5f, 2f)

private fun Float.speedLabel() = "×" + NumberFormat.getInstance(Locale.FRENCH).format(this)

@Composable
fun SpeedButton() {
    val playback = LocalContext.current.rafiq.playback
    var open by remember { mutableStateOf(false) }
    val description = stringResource(R.string.speed, playback.speed.speedLabel())
    Box {
        TextButton({ open = true }, Modifier.semantics { contentDescription = description }) { Text(playback.speed.speedLabel()) }
        DropdownMenu(open, { open = false }) {
            speeds.forEach { s ->
                DropdownMenuItem(
                    { Text(if (s == 1f) stringResource(R.string.speed_normal) else s.speedLabel()) },
                    { playback.chooseSpeed(s); open = false },
                    trailingIcon = { if (s == playback.speed) Icon(Icons.Default.Check, null) },
                )
            }
        }
    }
}

@Composable
private fun RepeatButton() {
    val playback = LocalContext.current.rafiq.playback
    IconToggleButton(playback.repeat, { playback.toggleRepeat() }) {
        Icon(painterResource(R.drawable.ic_repeat), stringResource(R.string.repeat))
    }
}

/** « Écouter » sous un texte du guide ou des invocations. Le son s'arrête quand on quitte la page. */
@Composable
fun ListenButtons(track: Track, title: String) {
    val audio = rememberAudio(track)
    when (val state = audio.state) {
        is AudioState.Ready -> ListenButtons(state.uri, title)
        else -> DownloadPrompt(track, title, audio)
    }
}

/** Un ou plusieurs versets, pris dans la récitation de leur sourate une fois celle-ci téléchargée. */
@Composable
fun ListenVerses(from: VersePlace, last: Int, times: Int = 1, choices: @Composable () -> Unit = {}) {
    val quran = rememberQuran() ?: return
    val app = LocalContext.current.rafiq
    val surah = quran.surah(from.surah)
    val audio = rememberAudio(surah.track)
    val ready = audio.state as? AudioState.Ready
    if (ready == null) {
        if (audio.state is AudioState.Missing) Small(stringResource(R.string.learn_verse_download, surah.name))
        DownloadPrompt(surah.track, surah.name, audio)
        return
    }
    var searching by remember(ready.uri) { mutableStateOf(true) }
    val timings by produceState<Timings?>(null, ready.uri) {
        value = withContext(Dispatchers.IO) { app.verseTimings.of(quran, from.surah, ready) }
        searching = false
    }
    val known = timings
    if (known == null) {
        if (searching) Small(stringResource(R.string.timing_searching)) else {
            Small(stringResource(R.string.memo_whole_audio))
            ListenButtons(ready.uri, surah.name)
        }
        return
    }
    ClipButton(ready.uri, stringResource(R.string.plan_place, surah.name, from.verse), from.verse, known.verses[from.verse - 1].first..known.verses[last - 1].last, times)
    choices()
    if (!known.exact) Small(stringResource(R.string.verse_near))
}

/** Bouton d'écoute d'un seul passage de l'enregistrement [uri]. */
@Composable
fun ClipButton(uri: String, title: String, verse: Int, clip: LongRange, times: Int) {
    val playback = LocalContext.current.rafiq.playback
    val id = playback.clipId(uri, verse, times)
    val playing = playback.current == id && playback.playing
    DisposableEffect(id) { onDispose { playback.stop(id) } }
    Button({ playback.toggleClip(id, title, clip, times) }) {
        if (playing) Icon(painterResource(R.drawable.ic_pause), null) else Icon(Icons.Default.PlayArrow, null)
        Text(stringResource(if (playing) R.string.pause else R.string.memo_listen), Modifier.padding(start = 8.dp))
    }
    if (playback.current == id && playback.failed) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ListenButtons(uri: String, title: String) {
    val playback = LocalContext.current.rafiq.playback
    val active = playback.current == uri
    val playing = active && playback.playing
    DisposableEffect(uri) { onDispose { playback.stop(uri) } }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ playback.toggle(uri, title) }) {
            // Le mot est écrit à côté : l'icône n'a pas à le redire.
            if (playing) Icon(painterResource(R.drawable.ic_pause), null) else Icon(Icons.Default.PlayArrow, null)
            Text(stringResource(if (playing) R.string.pause else R.string.listen), Modifier.padding(start = 8.dp))
        }
        SpeedButton()
        RepeatButton()
    }
    if (active && playback.failed) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
}
