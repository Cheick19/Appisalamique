package app.rafiq.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.rafiq.R
import app.rafiq.audio.Voice
import app.rafiq.rafiq

/** Le micro d'un écran, avec ses autorisations. */
class Microphone(val voice: Voice, private val request: (service: Boolean, action: () -> Unit) -> Unit) {
    var refused by mutableStateOf(false)
        internal set

    /** Lance [action] une fois le micro autorisé et, s'il sert au service vocal, l'accord donné. */
    fun use(service: Boolean, action: () -> Unit) = request(service, action)
}

/** Coupe le micro quand on quitte l'écran ou que le récitateur commence. */
@Composable
fun rememberMicrophone(): Microphone {
    val context = LocalContext.current
    val playback = context.rafiq.playback
    val voice = remember { Voice(context.applicationContext) }
    DisposableEffect(voice) { onDispose { voice.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.stop() }
    // Le micro entendrait le récitateur et validerait sa voix.
    val speech = context.rafiq.speech
    LaunchedEffect(playback.playing, speech.current) { if (playback.playing || speech.current != null) voice.stop() }

    val choices = remember { context.getSharedPreferences("voix", Context.MODE_PRIVATE) }
    var asking by remember { mutableStateOf<(() -> Unit)?>(null) }
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    var granted by remember { mutableStateOf<Boolean?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        if (it) waiting?.invoke()
        waiting = null
    }

    fun authorize(action: () -> Unit) {
        playback.pause()
        speech.stop()
        granted = null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) action()
        else { waiting = action; permission.launch(Manifest.permission.RECORD_AUDIO) }
    }

    val microphone = remember {
        Microphone(voice) { service, action ->
            if (service && !choices.getBoolean("accord", false)) asking = { authorize(action) } else authorize(action)
        }
    }
    microphone.refused = granted == false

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
    return microphone
}

@Composable
fun MicrophoneSettings() {
    val context = LocalContext.current
    TextButton({
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }) { Text(stringResource(R.string.voice_settings)) }
}
