package app.rafiq.data

import android.content.Context
import org.json.JSONObject

enum class Rank { OBLIGATORY, SUNNA, RECOMMENDED }

data class Step(
    val title: String,
    val body: String,
    val rank: Rank?,
    val source: String?,
    val recitations: List<Recitation>,
    /** Dessins de assets/dessins.json ; plusieurs forment une suite. */
    val images: List<String>,
    val verse: VerseRef? = null,
    val counter: Counter? = null,
)

/** Compte des gestes répétés. [hints] : ce qu'il faut faire ensuite, à tour de rôle. */
data class Counter(val id: String, val total: Int, val unit: String, val hints: List<String>)

/** [guided] : une étape par écran, à suivre en pratiquant ; sinon une page à lire. */
data class Lesson(
    val id: String,
    val title: String,
    val summary: String,
    val image: String,
    val guided: Boolean,
    val steps: List<Step>,
    val note: String?,
    val section: String? = null,
)

/** Contenu relu et corrigé dans assets/guide_malikite.json et guide_hajj.json, sans toucher au code. */
data class Guide(val reviewed: Boolean, val sources: List<String>, val lessons: List<Lesson>) {
    companion object {
        const val PRAYER = "guide_malikite.json"
        const val HAJJ = "guide_hajj.json"

        fun load(context: Context, file: String = PRAYER): Guide {
            val recitations = context.recitations()
            val root = JSONObject(context.asset(file))
            val lessons = root.getJSONArray("lessons").objects().map { l ->
                Lesson(
                    l.getString("id"), l.getString("title"), l.getString("summary"), l.getString("image"), l.getBoolean("guided"),
                    l.getJSONArray("steps").objects().map { s ->
                        Step(
                            s.getString("title"), s.optString("body"), s.text("rank")?.let(Rank::valueOf), s.text("source"),
                            s.optJSONArray("recite")?.strings().orEmpty().map(recitations::getValue),
                            s.optJSONArray("images")?.strings().orEmpty(),
                            s.text("verse")?.let(VerseRef::parse),
                            s.optJSONObject("counter")?.let {
                                Counter(it.getString("id"), it.getInt("total"), it.getString("unit"), it.optJSONArray("hints")?.strings().orEmpty())
                            },
                        )
                    },
                    l.text("note"), l.text("section"),
                )
            }
            return Guide(root.getBoolean("reviewed"), root.getJSONArray("sources").strings(), lessons)
        }
    }
}
