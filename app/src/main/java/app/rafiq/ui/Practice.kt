package app.rafiq.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.rafiq.R
import app.rafiq.audio.Voice
import app.rafiq.audio.Voice.Step
import app.rafiq.audio.WordMatcher
import app.rafiq.rafiq

/** Réciter un verset, ou un seul de ses mots, au micro. [visible] : le verset n'est pas caché. */
@Composable
fun Practice(verse: String, visible: Boolean) {
    val context = LocalContext.current
    val playback = context.rafiq.playback
    val voice = remember { Voice(context.applicationContext) }
    DisposableEffect(voice) { onDispose { voice.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.stop() }
    // Le micro entendrait le récitateur et validerait sa voix.
    LaunchedEffect(playback.playing) { if (playback.playing) voice.stop() }

    val words = remember(verse) { WordMatcher.words(verse) }
    // Un caractère par mot : « ? » pas encore dit, « 1 » reconnu, « 0 » à reprendre.
    var marks by rememberSaveable(verse) { mutableStateOf("?".repeat(words.size)) }
    var single by remember { mutableStateOf<Int?>(null) }

    val choices = remember { context.getSharedPreferences("voix", Context.MODE_PRIVATE) }
    var asking by remember { mutableStateOf<(() -> Unit)?>(null) }
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    var refused by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        if (granted) waiting?.invoke()
        waiting = null
    }

    fun withMicrophone(action: () -> Unit) {
        playback.pause()
        refused = false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) action()
        else { waiting = action; permission.launch(Manifest.permission.RECORD_AUDIO) }
    }

    fun recite(word: Int?) {
        val start = {
            withMicrophone {
                single = word
                voice.listen { heard ->
                    marks = if (word == null) WordMatcher.match(verse, heard).joinToString("") { if (it) "1" else "0" }
                    else marks.replaceRange(word, word + 1, if (WordMatcher.match(words[word], heard).single()) "1" else "0")
                }
            }
        }
        if (choices.getBoolean("accord", false)) start() else asking = start
    }

    asking?.let { start ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(stringResource(R.string.voice_consent)) },
            text = { Text(stringResource(R.string.voice_consent_d)) },
            confirmButton = {
                TextButton({ choices.edit { putBoolean("accord", true) }; asking = null; start() }) { Text(stringResource(R.string.voice_accept)) }
            },
            dismissButton = { TextButton({ asking = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.voice_title), style = MaterialTheme.typography.titleMedium)
            val tried = '0' in marks || '1' in marks
            if (visible || tried) {
                Text(stringResource(R.string.voice_word_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Words(words, marks, single.takeIf { voice.step == Step.LISTENING }) { recite(it) }
            }
            val status = when {
                voice.step == Step.LISTENING -> single?.let { stringResource(R.string.voice_say_word, words[it]) } ?: stringResource(R.string.voice_listening)
                voice.step == Step.CHECKING -> stringResource(R.string.voice_checking)
                voice.step == Step.RECORDING -> stringResource(R.string.voice_recording)
                refused -> stringResource(R.string.voice_refused)
                voice.problem != null -> stringResource(voice.problem!!)
                '?' !in marks && '0' !in marks -> stringResource(R.string.voice_all)
                tried -> stringResource(R.string.voice_count, marks.count { it == '1' }, words.size)
                else -> null
            }
            status?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium) }
            if (refused) TextButton({
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }) { Text(stringResource(R.string.voice_settings)) }
            Controls(
                voice, onRecite = { recite(null) }, onRecord = { withMicrophone(voice::record) },
                onReplay = { playback.pause(); voice.replay() },
            )
            Small(stringResource(R.string.voice_limits))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(voice: Voice, onRecite: () -> Unit, onRecord: () -> Unit, onReplay: () -> Unit) {
    when (voice.step) {
        Step.LISTENING -> Button(voice::finishListening, Modifier.fillMaxWidth()) { Text(stringResource(R.string.voice_done)) }
        Step.CHECKING -> Button({}, Modifier.fillMaxWidth(), enabled = false) { Text(stringResource(R.string.voice_done)) }
        Step.RECORDING, Step.REPLAYING -> Button(voice::stop, Modifier.fillMaxWidth()) { Text(stringResource(R.string.voice_stop)) }
        Step.IDLE -> {
            Button(onRecite, Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_mic), null)
                Text(stringResource(R.string.voice_recite), Modifier.padding(start = 8.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onRecord) { Text(stringResource(if (voice.recorded) R.string.voice_record_again else R.string.voice_record)) }
                if (voice.recorded) OutlinedButton(onReplay) {
                    Icon(Icons.Default.PlayArrow, null)
                    Text(stringResource(R.string.voice_replay), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Les mots, de droite à gauche. Un signe accompagne la couleur, pour qui les distingue mal. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Words(words: List<String>, marks: String, active: Int?, onWord: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            words.forEachIndexed { i, word ->
                val (background, ink) = when (marks[i]) {
                    '1' -> scheme.primaryContainer to scheme.onPrimaryContainer
                    '0' -> scheme.errorContainer to scheme.onErrorContainer
                    else -> scheme.surfaceContainerHighest to scheme.onSurface
                }
                val state = when (marks[i]) {
                    '1' -> stringResource(R.string.voice_word_ok)
                    '0' -> stringResource(R.string.voice_word_again)
                    else -> stringResource(R.string.voice_word_new)
                }
                Surface(
                    { onWord(i) }, Modifier.heightIn(min = 48.dp).semantics { stateDescription = state },
                    shape = RoundedCornerShape(14.dp), color = background, contentColor = ink,
                    border = if (active == i) BorderStroke(2.dp, scheme.primary) else null,
                ) {
                    val sign = when (marks[i]) { '1' -> " ✓"; '0' -> " ✗"; else -> "" }
                    Text(
                        word + sign, Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        style = arabic.copy(fontSize = 24.sp, lineHeight = 46.sp, textAlign = TextAlign.Center),
                    )
                }
            }
        }
    }
}
