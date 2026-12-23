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

/** Lecture complète du Coran en [parts] parties, une par jour. */
data class ReadingPlan(val parts: Int, val done: Int) {
    val isFinished get() = done >= parts
}

data class VersePlace(val surah: Int, val verse: Int) : Comparable<VersePlace> {
    override fun compareTo(other: VersePlace) = compareValuesBy(this, other, { it.surah }, { it.verse })
}

data class Verses(val basmala: String?, val list: List<String>)

/** Texte de Tanzil, dans assets/coran/texte.txt : sa licence interdit de le modifier. */
class Quran private constructor(
    val surahs: List<Surah>,
    private val text: Map<Int, List<String>>,
    private val french: List<List<Meaning>>,
    private val clips: Map<Int, List<LongRange>>,
) {
    fun surah(id: Int) = surahs[id - 1]

    /** Chaque verset, avec la longueur de texte cumulée jusqu'à sa fin. */
    private val places: List<Pair<VersePlace, Int>> by lazy {
        var length = 0
        surahs.flatMap { s -> text.getValue(s.id).mapIndexed { i, verse -> length += verse.length; VersePlace(s.id, i + 1) to length } }
    }

    /** Partie [index] (à partir de 0) d'une lecture en [parts] parties de longueur proche, sans couper de verset. */
    fun portion(index: Int, parts: Int): Pair<VersePlace, VersePlace> {
        val total = places.last().second.toLong()
        fun end(part: Int) = places.indexOfFirst { it.second >= total * part / parts }
        val first = if (index == 0) 0 else end(index) + 1
        return places[first].first to places[end(index + 1)].first
    }

    /** Traduction de Rachid Maach (assets/coran/traduction.json) : QuranEnc interdit aussi de la modifier. */
    fun meanings(id: Int) = french[id - 1]

    /** Début et fin de chaque verset (en ms) dans la récitation fournie, null si elles n'ont pas été relevées. */
    fun clips(id: Int): List<LongRange>? = clips[id]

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
            val clips = JSONObject(context.asset("coran/versets.json")).let { json ->
                json.keys().asSequence().associate { id ->
                    id.toInt() to json.getJSONArray(id).arrays().map { it.getLong(0)..it.getLong(1) }
                }
            }
            Quran(surahs, text, french, clips).also { loaded = it }
        }
    }
}

internal fun Context.surahs() = JSONArray(asset("coran/sourates.json")).objects().map {
    Surah(
        it.getInt("id"), it.getString("name"), it.getString("arabic"), it.getString("meaning"),
        it.getInt("verses"), it.text("audio"), it.optInt("seconds"), it.optInt("megabytes"),
    )
}
