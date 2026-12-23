package app.rafiq.audio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import app.rafiq.data.Track
import java.io.File

sealed interface AudioState {
    data class Ready(val uri: String, val bundled: Boolean) : AudioState
    data class Loading(val progress: Float?) : AudioState
    data class Missing(val failed: Boolean) : AudioState
    data object Unavailable : AudioState
}

/** Récitations : les sourates courtes sont dans l'application, les autres se téléchargent une par une. */
class QuranFiles(private val context: Context) {
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val ids = context.getSharedPreferences("downloads", Context.MODE_PRIVATE)
    private val bundled by lazy { context.assets.list(FOLDER).orEmpty().toSet() }

    private fun url(track: Track) = Uri.parse(BASE + Uri.encode(track.path, "/"))
    private fun fileName(track: Track) = "${track.id}.${track.path?.substringAfterLast('.')}"
    private fun file(track: Track) = context.getExternalFilesDir(FOLDER)?.let { File(it, fileName(track)) }

    fun state(track: Track): AudioState {
        val asset = "${track.id}.ogg"
        if (asset in bundled) return AudioState.Ready(bundled(asset), bundled = true)
        if (track.path == null) return AudioState.Unavailable

        val row = row(track)
        when (row?.status) {
            null, DownloadManager.STATUS_SUCCESSFUL -> Unit
            DownloadManager.STATUS_FAILED -> return AudioState.Missing(failed = true)
            else -> return AudioState.Loading(if (row.total > 0) row.done.toFloat() / row.total else null)
        }
        val file = file(track)
        return if (file != null && file.length() > 0) AudioState.Ready(Uri.fromFile(file).toString(), bundled = false)
        else AudioState.Missing(failed = false)
    }

    /** Renvoie false si le téléphone refuse le téléchargement (stockage absent, gestionnaire désactivé). */
    fun download(track: Track, title: String): Boolean {
        remove(track)
        return runCatching {
            val id = downloads.enqueue(
                DownloadManager.Request(url(track))
                    .setTitle(title)
                    .addRequestHeader("User-Agent", "Rafiq (application Android)")
                    .setDestinationInExternalFilesDir(context, FOLDER, fileName(track)),
            )
            ids.edit { putLong(track.id, id) }
        }.onFailure { Log.w("QuranFiles", "Téléchargement refusé", it) }.isSuccess
    }

    /** Annule un téléchargement en cours ou efface la récitation. */
    fun remove(track: Track) {
        row(track)?.let { downloads.remove(it.id) }
        ids.edit { remove(track.id) }
        file(track)?.delete()
    }

    private class Row(val id: Long, val status: Int, val done: Long, val total: Long)

    private fun row(track: Track): Row? {
        val id = ids.getLong(track.id, -1)
        if (id < 0) return null
        return downloads.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return null
            Row(
                id,
                c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
            )
        }
    }

    companion object {
        private const val FOLDER = "coran"

        /** Adresse d'une récitation fournie avec l'application. */
        fun bundled(file: String) = "asset:///$FOLDER/$file"

        private const val BASE = "https://upload.wikimedia.org/wikipedia/commons/"
    }
}
