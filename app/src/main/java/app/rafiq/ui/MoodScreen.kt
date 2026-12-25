package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Mood
import app.rafiq.data.MoodSky
import app.rafiq.data.Moods
import app.rafiq.data.VersePlace

@Composable
fun MoodCard(onOpen: () -> Unit) = Surface(
    onOpen, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer,
) {
    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))) { moodSky(MoodSky.CLOUD) }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.mood), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.mood_card), style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}

/** Le choix n'est enregistré nulle part. [onAct] : l'acte est fait, sans dire lequel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodScreen(onAct: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val moods = remember { Moods.load(context) }
    // Gardé seulement le temps d'une rotation.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val mood = moods.list.firstOrNull { it.id == open }
    val back = { if (mood != null) open = null else onBack() }
    BackHandler(onBack = back)
    Scaffold(topBar = {
        TopAppBar({ Text(mood?.title ?: stringResource(R.string.mood)) }, navigationIcon = {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        })
    }) { padding ->
        // Chaque état commence en haut de la page.
        key(open) {
            Column(
                Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (mood == null) Choices(moods) { open = it } else Answer(mood, onAct)
                if (!moods.reviewed) Notice(stringResource(R.string.mood_unreviewed))
            }
        }
    }
}

@Composable
private fun Choices(moods: Moods, onPick: (String) -> Unit) {
    Text(stringResource(R.string.mood_intro), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge)
    moods.list.chunked(2).forEach { pair ->
        Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
            pair.forEach { mood ->
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { onPick(mood.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(92.dp).clipToBounds()) { moodSky(mood.sky) }
                    Text(mood.title, Modifier.padding(horizontal = 8.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
    Small(stringResource(R.string.mood_private), Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun Answer(mood: Mood, onAct: () -> Unit) {
    var done by rememberSaveable { mutableStateOf(false) }
    Canvas(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(24.dp))) { moodSky(mood.sky) }
    Text(mood.word, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)

    SectionTitle(stringResource(R.string.mood_verse), Modifier.padding(start = 4.dp, top = 8.dp))
    mood.lead?.let { Text(it, Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    VerseBlock(mood.verse)
    ListenVerses(VersePlace(mood.verse.surah, mood.verse.verses.first), mood.verse.verses.last)

    SectionTitle(stringResource(R.string.mood_hadith), Modifier.padding(start = 4.dp, top = 8.dp))
    Panel {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(mood.hadith, style = MaterialTheme.typography.bodyLarge)
            Small(mood.hadithSource)
        }
    }

    SectionTitle(stringResource(R.string.mood_recite), Modifier.padding(start = 4.dp, top = 8.dp))
    RecitationBlock(mood.recitation)

    SectionTitle(stringResource(R.string.mood_act), Modifier.padding(start = 4.dp, top = 8.dp))
    Panel {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Illustration(mood.act.image, Modifier.fillMaxWidth().height(110.dp))
            Text(mood.act.title, style = MaterialTheme.typography.titleMedium)
            Text(mood.act.body, style = MaterialTheme.typography.bodyLarge)
            Small(mood.act.source)
            if (done) Text(
                stringResource(R.string.mood_done), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary,
            ) else Button({ done = true; onAct() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.practice_do)) }
        }
    }
    if (mood.care) Notice(stringResource(R.string.mood_care))
}
