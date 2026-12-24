package app.rafiq.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.rafiq.domain.NotificationMode
import app.rafiq.rafiq

/** Joue l'adhan en entier, même écran éteint, avec un bouton pour l'arrêter. */
class AdhanService : Service() {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private val audio get() = getSystemService(AudioManager::class.java)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(TITLE)
        val body = intent?.getStringExtra(BODY)
        val uri = intent?.getStringExtra(URI)
        if (intent?.action == STOP || title == null || body == null || uri == null) {
            finish(null, null)
            return START_NOT_STICKY
        }
        val stop = PendingIntent.getService(
            this, 0, Intent(this, AdhanService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        ServiceCompat.startForeground(
            this, Notifications.PRAYER_ID,
            Notifications.build(this, title, body, NotificationMode.ADHAN, stop),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        play(Uri.parse(uri), title, body)
        return START_NOT_STICKY
    }

    private fun play(uri: Uri, title: String, body: String) {
        releasePlayer()
        rafiq.playback.pause()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        // Les autres sons se taisent pendant l'adhan ; si un appel arrive, c'est l'adhan qui s'arrête.
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) finish(title, body)
            }.build()
        focus = request
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            // Un appel est en cours : on prévient sans l'adhan.
            finish(title, body)
            return
        }
        val p = MediaPlayer()
        player = p
        try {
            p.setAudioAttributes(attributes)
            p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            p.setOnPreparedListener { it.start() }
            p.setOnCompletionListener { finish(title, body, NotificationMode.SILENT) }
            p.setOnErrorListener { _, _, _ -> unreadable(uri, title, body); true }
            p.setDataSource(this, uri)
            p.prepareAsync()
        } catch (e: Exception) {
            Log.w("AdhanService", "Adhan illisible", e)
            unreadable(uri, title, body)
        }
    }

    /** Le fichier de l'utilisateur ne se lit plus : on joue l'adhan de l'application, et sinon le son court. */
    private fun unreadable(uri: Uri, title: String, body: String) {
        val included = Adhan.included(this)
        if (included != null && uri.scheme != included.scheme) play(included, title, body)
        else finish(title, body, NotificationMode.SOUND)
    }

    private fun finish(title: String?, body: String?, mode: NotificationMode = NotificationMode.SILENT) {
        releasePlayer()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (title != null && body != null) Notifications.show(this, Notifications.build(this, title, body, mode))
        stopSelf()
    }

    private fun releasePlayer() {
        player?.release()
        player = null
        focus?.let(audio::abandonAudioFocusRequest)
        focus = null
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    companion object {
        private const val STOP = "app.rafiq.STOP_ADHAN"
        private const val TITLE = "title"
        private const val BODY = "body"
        private const val URI = "uri"

        /** Renvoie false si l'adhan ne doit pas ou ne peut pas être joué maintenant. */
        fun start(c: Context, title: String, body: String, uri: Uri): Boolean {
            // On respecte le mode silencieux ou vibreur : l'utilisateur est peut-être à la mosquée.
            val audio = c.getSystemService(AudioManager::class.java)
            if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || audio.getStreamVolume(AudioManager.STREAM_ALARM) == 0) return false
            val intent = Intent(c, AdhanService::class.java).putExtra(TITLE, title).putExtra(BODY, body).putExtra(URI, uri.toString())
            return try {
                ContextCompat.startForegroundService(c, intent)
                true
            } catch (e: IllegalStateException) {
                Log.w("AdhanService", "Démarrage refusé par le système", e)
                false
            }
        }
    }
}
