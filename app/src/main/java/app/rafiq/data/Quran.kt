package app.rafiq.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Récitation d'une sourate ou d'un passage. [path] : fichier chez Wikimedia, null s'il n'existe pas encore. */
data class Track(val id: String, val path: String?, val megabytes: Int)

/** [audio] : chemin du fichier chez Wikimedia, null si le récitateur n'a pas encore publié la sourate. */
data class Surah(
    val id: Int,
    val name: String,
    val arabic: String,
    val meaning: String,
    val verseCount: Int,
    val audio: String?,
    val seconds: Int,
    /** Taille approchée du fichier à télécharger. */
    val megabytes: Int,
) {
    val track get() = Track("%03d".format(Locale.ROOT, id), audio, megabytes)
}

/** Sens d'un verset. Les appels de note, comme [1], renvoient à [notes]. */
data class Meaning(val text: String, val notes: String?)

data class Verses(val basmala: String?, val list: List<String>)

/** Texte de Tanzil, dans assets/coran/texte.txt : sa licence interdit de le modifier. */
class Quran private constructor(
    val surahs: List<Surah>,
    private val text: Map<Int, List<String>>,
    private val french: List<List<Meaning>>,
) {
    fun surah(id: Int) = surahs[id - 1]

    /** Traduction de Rachid Maach (assets/coran/traduction.json) : QuranEnc interdit aussi de la modifier. */
    fun meanings(id: Int) = french[id - 1]

    /** Tanzil place la basmala en tête du premier verset : on la sépare pour l'affichage, sans rien changer. */
    fun verses(id: Int): Verses {
        val all = text.getValue(id)
        if (id == 1 || id == 9) return Verses(null, all)
        val words = all.first().split(" ", limit = 5)
        return Verses(words.take(4).joinToString(" "), listOf(words[4]) + all.drop(1))
    }

    companion object {
        @Volatile var loaded: Quran? = null
            private set

        suspend fun load(context: Context): Quran = loaded ?: withContext(Dispatchers.IO) {
            val surahs = context.surahs()
            val text = context.asset("coran/texte.txt").lineSequence()
                .map { it.split('|') }.filter { it.size == 3 }
                .groupBy({ it[0].toInt() }, { it[2] })
            val french = JSONObject(context.asset("coran/traduction.json")).getJSONArray("surahs").arrays().map { surah ->
                surah.arrays().map { Meaning(it.getString(0), if (it.length() > 1) it.getString(1) else null) }
            }
            Quran(surahs, text, french).also { loaded = it }
        }
    }
}

internal fun Context.surahs() = JSONArray(asset("coran/sourates.json")).objects().map {
    Surah(
        it.getInt("id"), it.getString("name"), it.getString("arabic"), it.getString("meaning"),
        it.getInt("verses"), it.text("audio"), it.optInt("seconds"), it.optInt("megabytes"),
    )
}
