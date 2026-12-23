package app.rafiq.audio

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Lecteur unique de l'application. Le morceau courant est désigné par l'adresse de son fichier. */
class Playback(private val context: Context) {
    var current by mutableStateOf<String?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var repeat by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    /** Vitesse de lecture, gardée d'une fois sur l'autre. */
    private val choices = context.getSharedPreferences("lecture", Context.MODE_PRIVATE)
    var speed by mutableFloatStateOf(choices.getFloat("vitesse", 1f))
        private set

    fun chooseSpeed(value: Float) {
        speed = value
        choices.edit { putFloat("vitesse", value) }
        controller?.setPlaybackSpeed(value)
    }

    private var controller: MediaController? = null
    private var connecting = false

    val position get() = controller?.currentPosition ?: 0L
    val duration get() = controller?.duration?.takeIf { it != C.TIME_UNSET } ?: 0L

    /** Un verset, lu [times] fois. L'adresse porte le verset après « # » : le lecteur de fichiers l'ignore. */
    fun clipId(uri: String, verse: Int, times: Int) = "$uri#$verse-$times"

    fun toggleClip(id: String, title: String, clip: LongRange, times: Int) = toggle(id, title, clip, times)

    fun toggle(uri: String, title: String, from: Long = 0) = toggle(uri, title, null, 1, from)

    private fun toggle(uri: String, title: String, clip: LongRange?, times: Int, from: Long = 0) {
        val c = controller
        when {
            current != uri || c == null -> start(uri, title, clip, times, from)
            playing -> c.pause()
            else -> {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0)
                c.play()
            }
        }
    }

    fun toggleRepeat() {
        repeat = !repeat
        controller?.let(::applyRepeat)
    }

    fun seekTo(ms: Long) { controller?.seekTo(ms) }

    fun pause() { controller?.pause() }

    /** Arrête [uri] s'il est en cours, sans toucher à un autre morceau. */
    fun stop(uri: String) {
        if (current != uri) return
        current = null
        controller?.run { stop(); clearMediaItems() }
    }

    /** Arrête la récitation [track], entière ou par verset. */
    fun stopAll(track: String) { current?.let { if ("/$track." in it) stop(it) } }

    private class Pending(val item: MediaItem, val times: Int, val from: Long)

    private var pending: Pending? = null

    private fun start(uri: String, title: String, clip: LongRange?, times: Int, from: Long) {
        current = uri
        failed = false
        val item = MediaItem.Builder().setMediaId(uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(RECITER).build())
        if (clip != null) item.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.first).setEndPositionMs(clip.last).build(),
        )
        pending = Pending(item.build(), times, from)
        if (controller != null) playPending() else connect()
    }

    private fun playPending() {
        val next = pending ?: return
        val c = controller ?: return
        pending = null
        // L'écran a pu être quitté pendant la connexion.
        if (current != next.item.mediaId) return
        applyRepeat(c)
        // Un verset a son propre nombre de répétitions.
        if (next.item.clippingConfiguration != MediaItem.ClippingConfiguration.UNSET) c.repeatMode = Player.REPEAT_MODE_OFF
        c.setPlaybackSpeed(speed)
        c.setMediaItems(List(next.times) { next.item }, 0, next.from)
        c.prepare()
        c.play()
    }

    private fun applyRepeat(c: MediaController) {
        c.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    private fun connect() {
        if (connecting) return
        connecting = true
        val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java)))
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    this@Playback.controller = null
                    playing = false
                    current = null
                }
            })
            .buildAsync()
        future.addListener({
            connecting = false
            controller = runCatching { future.get() }.getOrNull()
            controller?.addListener(events) ?: run { failed = true }
            playPending()
        }, ContextCompat.getMainExecutor(context))
    }

    private val events = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        override fun onPlayerError(error: PlaybackException) { failed = true }
    }

    companion object { const val RECITER = "Aaqib Azeez" }
}
