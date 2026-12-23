package app.rafiq.audio

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.rafiq.R
import java.io.File

/**
 * Le micro de l'apprentissage : faire reconnaître ses mots par le service vocal du téléphone, ou s'enregistrer pour se
 * réécouter. L'enregistrement reste dans le téléphone et disparaît avec [release].
 */
class Voice(private val context: Context) {
    enum class Step { IDLE, LISTENING, CHECKING, RECORDING, REPLAYING }

    var step by mutableStateOf(Step.IDLE)
        private set
    var recorded by mutableStateOf(false)
        private set

    @get:StringRes
    var problem by mutableStateOf<Int?>(null)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private val take = File(context.cacheDir, "ma-voix.m4a")

    // --- Reconnaissance

    /** [onHeard] reçoit les façons dont le téléphone a compris ce qui a été dit. */
    fun listen(onHeard: (List<String>) -> Unit) {
        stop()
        problem = null
        val local = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        when {
            local -> listen(true, onHeard)
            SpeechRecognizer.isRecognitionAvailable(context) -> listen(false, onHeard)
            else -> problem = R.string.voice_unavailable
        }
    }

    /** [local] : dans le téléphone, sans internet. S'il n'y connaît pas l'arabe, on passe au service habituel. */
    private fun listen(local: Boolean, onHeard: (List<String>) -> Unit) {
        val service = if (local && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = service
        step = Step.LISTENING
        // Certains services ne remplissent que les résultats provisoires.
        var partial = emptyList<String>()
        fun finish(heard: List<String>, @StringRes error: Int) {
            if (recognizer !== service) return
            closeRecognizer()
            step = Step.IDLE
            if (heard.isEmpty()) problem = error else onHeard(heard)
        }
        giveUp = { finish(partial, R.string.voice_nothing) }
        service.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(results: Bundle?) { results.texts().let { if (it.isNotEmpty()) partial = it } }
            override fun onResults(results: Bundle?) = finish(results.texts().ifEmpty { partial }, R.string.voice_nothing)
            override fun onEndOfSpeech() { if (recognizer === service) check() }
            override fun onError(error: Int) {
                if (recognizer !== service) return
                if (local && error in noArabic && SpeechRecognizer.isRecognitionAvailable(context)) {
                    closeRecognizer()
                    listen(false, onHeard)
                } else finish(partial, message(error))
            }
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        service.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                // On marque des pauses en récitant.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L),
        )
    }

    private var giveUp: () -> Unit = {}

    /** La personne a fini de parler. */
    fun finishListening() {
        if (step != Step.LISTENING) return
        recognizer?.stopListening()
        check()
    }

    private fun check() {
        step = Step.CHECKING
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ giveUp() }, 10_000)
    }

    private fun closeRecognizer() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
    }

    @StringRes
    private fun message(error: Int) = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> R.string.voice_nothing
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> R.string.voice_network
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_service_denied
        in noArabic -> R.string.voice_unavailable
        else -> R.string.voice_error
    }

    // --- Enregistrement

    fun record() {
        stop()
        problem = null
        recorded = false
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        recorder = r
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(96_000)
            r.setMaxDuration(MAX_MS)
            r.setOutputFile(take.path)
            r.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stop() }
            r.prepare()
            r.start()
            step = Step.RECORDING
        } catch (_: Exception) {
            r.release()
            recorder = null
            problem = R.string.voice_error
        }
    }

    fun replay() {
        stop()
        val p = MediaPlayer()
        player = p
        try {
            p.setDataSource(take.path)
            p.setOnCompletionListener { stop() }
            p.prepare()
            p.start()
            step = Step.REPLAYING
        } catch (_: Exception) {
            p.release()
            player = null
            problem = R.string.voice_error
        }
    }

    /** Arrête ce qui est en cours ; un enregistrement commencé est gardé. */
    fun stop() {
        closeRecognizer()
        recorder?.let {
            // Échoue si l'enregistrement est trop court pour contenir un son.
            recorded = runCatching { it.stop() }.isSuccess
            if (!recorded) problem = R.string.voice_nothing
            it.release()
        }
        recorder = null
        player?.release()
        player = null
        step = Step.IDLE
    }

    fun release() {
        stop()
        take.delete()
        recorded = false
    }

    private fun Bundle?.texts() =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

    private companion object {
        const val MAX_MS = 180_000

        /** ERROR_LANGUAGE_NOT_SUPPORTED et ERROR_LANGUAGE_UNAVAILABLE. */
        val noArabic = listOf(12, 13)
    }
}
