package app.rafiq.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/** Un des noms d'Allah. [name] sert aussi d'identifiant dans la progression. */
data class DivineName(
    val name: String,
    val arabic: String,
    val meaning: String,
    /** Une façon de vivre avec ce nom aujourd'hui. */
    val live: String,
    val verse: VerseRef?,
    val source: String?,
    /** Vrai si le texte cité contient le nom lui-même, faux s'il en porte seulement le sens. */
    val exact: Boolean,
)

/** Les 99 noms, dans l'ordre de Tirmidhi 3507 (assets/noms.json). */
class Names private constructor(val reviewed: Boolean, val list: List<DivineName>) {
    companion object {
        @Volatile private var loaded: Names? = null

        fun load(context: Context): Names = loaded ?: JSONObject(context.asset("noms.json")).let { root ->
            Names(
                root.getBoolean("reviewed"),
                root.getJSONArray("names").objects().map {
                    DivineName(
                        it.getString("name"), it.getString("arabic"), it.getString("meaning"), it.getString("live"),
                        it.text("verse")?.let(VerseRef::parse), it.text("source"), it.getBoolean("exact"),
                    )
                },
            ).also { loaded = it }
        }

        /** Le nom du jour change chaque jour et parcourt toute la liste. */
        fun indexOf(day: LocalDate, size: Int) = Math.floorMod(day.toEpochDay(), size.toLong()).toInt()
    }
}
