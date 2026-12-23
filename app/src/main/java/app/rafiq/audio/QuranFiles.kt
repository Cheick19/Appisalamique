package app.rafiq.audio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import app.rafiq.data.Surah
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

    private fun url(surah: Surah) = Uri.parse(BASE + Uri.encode(surah.audio, "/"))
    private fun fileName(surah: Surah) = "%03d.%s".format(java.util.Locale.ROOT, surah.id, surah.audio?.substringAfterLast('.'))
    private fun file(surah: Surah) = context.getExternalFilesDir(FOLDER)?.let { File(it, fileName(surah)) }

    fun state(surah: Surah): AudioState {
        val asset = "%03d.ogg".format(java.util.Locale.ROOT, surah.id)
        if (asset in bundled) return AudioState.Ready(bundled(asset), bundled = true)
        if (surah.audio == null) return AudioState.Unavailable

        val row = row(surah)
        when (row?.status) {
            null, DownloadManager.STATUS_SUCCESSFUL -> Unit
            DownloadManager.STATUS_FAILED -> return AudioState.Missing(failed = true)
            else -> return AudioState.Loading(if (row.total > 0) row.done.toFloat() / row.total else null)
        }
        val file = file(surah)
        return if (file != null && file.length() > 0) AudioState.Ready(Uri.fromFile(file).toString(), bundled = false)
        else AudioState.Missing(failed = false)
    }

    /** Renvoie false si le téléphone refuse le téléchargement (stockage absent, gestionnaire désactivé). */
    fun download(surah: Surah, title: String): Boolean {
        remove(surah)
        return runCatching {
            val id = downloads.enqueue(
                DownloadManager.Request(url(surah))
                    .setTitle(title)
                    .addRequestHeader("User-Agent", "Rafiq (application Android)")
                    .setDestinationInExternalFilesDir(context, FOLDER, fileName(surah)),
            )
            ids.edit { putLong(surah.id.toString(), id) }
        }.onFailure { Log.w("QuranFiles", "Téléchargement refusé", it) }.isSuccess
    }

    /** Annule un téléchargement en cours ou efface la récitation. */
    fun remove(surah: Surah) {
        row(surah)?.let { downloads.remove(it.id) }
        ids.edit { remove(surah.id.toString()) }
        file(surah)?.delete()
    }

    private class Row(val id: Long, val status: Int, val done: Long, val total: Long)

    private fun row(surah: Surah): Row? {
        val id = ids.getLong(surah.id.toString(), -1)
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
