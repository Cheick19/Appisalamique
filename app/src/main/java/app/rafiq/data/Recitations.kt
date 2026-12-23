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
    /** Notes du traducteur, pour les passages du Coran. */
    val footnotes: String?,
    val note: String?,
    val source: String,
    val image: String?,
    val track: Track?,
)

/** Textes arabes partagés par le guide de prière et les invocations (assets/textes.json). */
internal fun Context.recitations(): Map<String, Recitation> {
    val surahs = surahs()
    return JSONArray(asset("textes.json")).objects().map { recitation(it, surahs) }.associateBy { it.id }
}

private fun recitation(it: JSONObject, surahs: List<Surah>): Recitation {
    val id = it.getString("id")
    // Une sourate entière partage son fichier avec l'onglet Coran ; un passage a le sien.
    val track = if (it.has("surah")) surahs[it.getInt("surah") - 1].track
    else it.text("audio")?.let { path -> Track(id, path, it.getInt("megabytes")) }
    return Recitation(
        id, it.getString("title"), it.getString("arabic"), it.getString("phonetic"),
        it.getString("meaning"), it.text("footnotes"), it.text("note"), it.getString("source"), it.text("image"), track,
    )
}

internal fun Context.asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }

internal fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
internal fun JSONArray.arrays() = (0 until length()).map(::getJSONArray)
internal fun JSONArray.strings() = (0 until length()).map(::getString)
internal fun JSONObject.text(key: String) = if (has(key)) getString(key) else null
