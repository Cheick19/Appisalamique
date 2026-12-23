package app.rafiq.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Recitation(
    val id: String,
    val title: String,
    val arabic: String,
    val phonetic: String,
    val meaning: String,
    val note: String?,
    val source: String,
    val image: String?,
    /** Fichier de assets/coran. */
    val audio: String?,
)

/** Textes arabes partagés par le guide de prière et les invocations (assets/textes.json). */
internal fun Context.recitations(): Map<String, Recitation> = JSONArray(asset("textes.json")).objects().map {
    Recitation(
        it.getString("id"), it.getString("title"), it.getString("arabic"), it.getString("phonetic"),
        it.getString("meaning"), it.text("note"), it.getString("source"), it.text("image"), it.text("audio"),
    )
}.associateBy { it.id }

internal fun Context.asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }

internal fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
internal fun JSONArray.strings() = (0 until length()).map(::getString)
internal fun JSONObject.text(key: String) = if (has(key)) getString(key) else null
