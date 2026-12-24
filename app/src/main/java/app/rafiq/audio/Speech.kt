package app.rafiq.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * La voix arabe du téléphone, pour entendre une invocation dont l'application n'a pas d'enregistrement.
 * Jamais pour le Coran, qui garde son récitateur.
 */
class Speech(private val context: Context) {
    enum class Problem { NO_ARABIC, FAILED }

    /** Ce qui est lu en ce moment, tel que demandé à [toggle]. */
    var current by mutableStateOf<String?>(null)
        private set

    /** Place, dans le texte lu, du mot en train d'être dit ; -1 si la voix ne l'indique pas. */
    var spoken by mutableStateOf(-1)
        private set
    var problem by mutableStateOf<Problem?>(null)
        private set

    /** Dernière lecture demandée, pour dire le problème au bon endroit. */
    var asked by mutableStateOf<String?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false

    /** Change à chaque demande : les signaux d'une lecture arrêtée sont ignorés. */
    private var turn = 0

    fun toggle(id: String, text: String, times: Int, speed: Float) {
        if (current == id) return stop()
        stop()
        problem = null
        current = id
        asked = id
        val mine = turn
        prepare(mine) { say(mine, text, times, speed) }
    }

    fun stop() {
        turn++
        current = null
        spoken = -1
        if (ready) tts?.stop()
        audio.abandonAudioFocusRequest(focus)
    }

    /** Page du téléphone où ajouter la voix arabe. */
    fun install() {
        val pages = listOf(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA), Intent("com.android.settings.TTS_SETTINGS"))
        pages.firstOrNull { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
        // La voix sera cherchée de nouveau au prochain essai.
        close()
        problem = null
    }

    /** Cherche une voix arabe dans le moteur choisi par la personne, puis dans les autres. */
    private fun prepare(mine: Int, then: () -> Unit) {
        if (ready) return then()
        close()
        open(mine, null, null, then)
    }

    private fun open(mine: Int, engine: String?, left: List<String>?, then: () -> Unit) {
        var opened: TextToSpeech? = null
        opened = TextToSpeech(context, { status ->
            // L'appel peut venir avant la fin du constructeur, ou d'un autre fil.
            main.post {
                val voice = opened
                if (mine != turn || voice == null || tts !== voice) {
                    if (tts !== voice) voice?.shutdown()
                    return@post
                }
                if (status == TextToSpeech.SUCCESS && voice.setLanguage(ARABIC) >= TextToSpeech.LANG_AVAILABLE) {
                    voice.setAudioAttributes(sound)
                    voice.setOnUtteranceProgressListener(progress)
                    ready = true
                    then()
                    return@post
                }
                val others = left ?: runCatching { voice.engines.map { it.name } - voice.defaultEngine.orEmpty() }.getOrDefault(emptyList())
                close()
                if (others.isEmpty()) fail(Problem.NO_ARABIC) else open(mine, others.first(), others.drop(1), then)
            }
        }, engine)
        tts = opened
    }

    private fun close() {
        ready = false
        tts?.shutdown()
        tts = null
    }

    private fun fail(why: Problem) {
        stop()
        problem = why
    }

    private fun say(mine: Int, text: String, times: Int, speed: Float) {
        val voice = tts ?: return
        audio.requestAudioFocus(focus)
        // Plus lent que la parole courante : on écoute pour répéter.
        voice.setSpeechRate(0.75f * speed)
        var queued = TextToSpeech.SUCCESS
        for (n in 1..times) {
            queued = voice.speak(spokenForm(text), if (n == 1) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, if (n == times) "$mine:fin" else "$mine:")
            if (queued != TextToSpeech.SUCCESS) break
            // Le temps de répéter.
            if (n < times) voice.playSilentUtterance(1_200, TextToSpeech.QUEUE_ADD, "$mine:")
        }
        if (queued != TextToSpeech.SUCCESS) { close(); fail(Problem.FAILED) }
    }

    private fun on(utterance: String?, action: (end: Boolean) -> Unit) = main.post {
        if (utterance?.substringBefore(':') == turn.toString() && current != null) action(utterance.endsWith("fin"))
    }

    private val progress = object : UtteranceProgressListener() {
        override fun onStart(id: String?) { on(id) { spoken = -1 } }
        override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) { on(id) { spoken = start } }
        override fun onDone(id: String?) { on(id) { end -> if (end) stop() else spoken = -1 } }
        @Deprecated("Remplacé par onError(id, code)", ReplaceWith(""))
        override fun onError(id: String?) { on(id) { fail(Problem.FAILED) } }
        override fun onError(id: String?, code: Int) { on(id) { fail(Problem.FAILED) } }
    }

    private val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(sound)
        .setOnAudioFocusChangeListener({ if (it < 0) stop() }, main).build()

    companion object {
        private val ARABIC = Locale.forLanguageTag("ar")

        /**
         * Le texte tel qu'on le dit : la dernière voyelle tombe à l'arrêt (« qadîr », pas « qadîrun »).
         * Garde la même longueur, pour que la place d'un mot soit la même dans le texte affiché.
         */
        fun spokenForm(text: String) = beforePause.replace(text) { m ->
            val (letter, marks, alef) = m.destructured
            // « ʿalayya », « huwa » : cette voyelle se garde.
            if (letter in "يو" && FATHA in marks) return@replace m.value
            val shadda = if (SHADDA in marks) "$SHADDA" else ""
            val rest = when {
                alef.isNotEmpty() -> shadda + FATHA
                letter in "ةا" || shadda.isNotEmpty() -> shadda
                else -> "$SUKUN"
            }
            // Les signes retirés laissent la place à des espaces, avant la ponctuation.
            (letter + rest + alef).padEnd(m.value.length)
        }

        private const val SHADDA = '\u0651'
        private const val SUKUN = '\u0652'
        private const val FATHA = '\u064E'

        /** Dernière lettre avant une ponctuation ou la fin, avec ses voyelles, et l'alif qui suit un « an ». */
        private val beforePause = Regex("(\\p{L})([\u064B-\u0652]+)((?<=\u064B\u0651?)ا)?(?=\\s*(?:[،.؛]|$))")
    }
}
