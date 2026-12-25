package app.rafiq.data

import android.content.Context
import org.json.JSONObject

/** Un ciel par état : jamais de visage. Le nom des entrées est dans assets/coeur.json, en minuscules. */
enum class MoodSky { SUN, RAIN, WIND, STORM, LONELY, FOG, DUSK, STARS, DRIZZLE, DRY, FAR, CLOUD }

/**
 * Ce que l'on ressent, et de quoi avancer. [lead] dit qui parle dans le verset, quand il ne se comprend pas seul.
 * [care] : rappeler que parler à quelqu'un et se faire soigner sont aussi des moyens.
 */
data class Mood(
    val id: String, val title: String, val sky: MoodSky, val word: String, val lead: String?, val verse: VerseRef,
    val hadith: String, val hadithSource: String, val recitation: Recitation, val act: Practice, val care: Boolean,
)

/** Contenu dans assets/coeur.json, relu et corrigé sans toucher au code. */
class Moods private constructor(val reviewed: Boolean, val list: List<Mood>) {
    companion object {
        fun load(context: Context): Moods {
            val texts = context.recitations()
            val root = JSONObject(context.asset("coeur.json"))
            return Moods(root.getBoolean("reviewed"), root.getJSONArray("moods").objects().map {
                val act = it.getJSONObject("act")
                Mood(
                    it.getString("id"), it.getString("title"), MoodSky.valueOf(it.getString("sky").uppercase(java.util.Locale.ROOT)), it.getString("word"),
                    it.text("lead"), VerseRef.parse(it.getString("verse")), it.getString("hadith"), it.getString("hadithSource"),
                    texts.getValue(it.getString("recite")),
                    Practice(it.getString("id"), act.getString("title"), act.getString("body"), act.getString("source"), act.getString("image"), emptyList()),
                    it.optBoolean("care"),
                )
            })
        }
    }
}
