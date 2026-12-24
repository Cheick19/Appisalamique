package app.rafiq.data

import android.content.Context
import app.rafiq.domain.Phrase
import app.rafiq.domain.phrases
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
    /** Numéro de la sourate, quand le texte est une sourate entière. */
    val surah: Int? = null,
    /** Morceaux à apprendre l'un après l'autre. */
    val phrases: List<Phrase> = emptyList(),
) {
    /** Le Coran ne se fait jamais lire par la voix du téléphone. */
    val isQuran get() = source.startsWith("Coran")

    /** Verset d'où vient une invocation du Coran. */
    val place get() = Regex("^Coran (\\d+):(\\d+)").find(source)?.destructured?.let { (s, v) -> VersePlace(s.toInt(), v.toInt()) }

    val lastVerse get() = Regex("^Coran \\d+:\\d+-(\\d+)").find(source)?.groupValues?.get(1)?.toInt() ?: place?.verse
}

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
    val arabic = it.getString("arabic")
    val phonetic = it.getString("phonetic")
    val parts = it.optJSONArray("parts")?.arrays().orEmpty().map { p -> p.getInt(0) to p.getInt(1) }
    return Recitation(
        id, it.getString("title"), arabic, phonetic,
        it.getString("meaning"), it.text("footnotes"), it.text("note"), it.getString("source"), it.text("image"), track,
        surah = if (it.has("surah")) it.getInt("surah") else null, phrases = phrases(arabic, phonetic, parts),
    )
}

internal fun Context.asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }

internal fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
internal fun JSONArray.arrays() = (0 until length()).map(::getJSONArray)
internal fun JSONArray.strings() = (0 until length()).map(::getString)
internal fun JSONObject.text(key: String) = if (has(key)) getString(key) else null
