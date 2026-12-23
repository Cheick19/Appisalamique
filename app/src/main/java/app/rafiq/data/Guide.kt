package app.rafiq.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Rank { OBLIGATORY, SUNNA, RECOMMENDED }

enum class Pose { STAND, RAISE, BOW, PROSTRATE, SIT }

data class Recitation(
    val id: String,
    val title: String,
    val arabic: String,
    val phonetic: String,
    val meaning: String,
    val note: String?,
    val source: String,
)

data class Step(
    val title: String,
    val body: String,
    val rank: Rank?,
    val source: String?,
    val recitations: List<Recitation>,
    val pose: Pose?,
)

/** [guided] : une étape par écran, à suivre en pratiquant ; sinon une page à lire. */
data class Lesson(
    val id: String,
    val title: String,
    val summary: String,
    val guided: Boolean,
    val steps: List<Step>,
    val note: String?,
)

/** Contenu relu et corrigé dans assets/guide_malikite.json, sans toucher au code. */
data class Guide(val reviewed: Boolean, val sources: List<String>, val lessons: List<Lesson>) {
    companion object {
        fun load(context: Context): Guide =
            parse(context.assets.open("guide_malikite.json").bufferedReader().use { it.readText() })

        fun parse(text: String): Guide {
            val root = JSONObject(text)
            val recitations = root.getJSONArray("recitations").objects().map {
                Recitation(
                    it.getString("id"), it.getString("title"), it.getString("arabic"), it.getString("phonetic"),
                    it.getString("meaning"), it.text("note"), it.getString("source"),
                )
            }.associateBy { it.id }
            val lessons = root.getJSONArray("lessons").objects().map { l ->
                Lesson(
                    l.getString("id"), l.getString("title"), l.getString("summary"), l.getBoolean("guided"),
                    l.getJSONArray("steps").objects().map { s ->
                        Step(
                            s.getString("title"), s.optString("body"), s.text("rank")?.let(Rank::valueOf), s.text("source"),
                            s.optJSONArray("recite")?.strings().orEmpty().map(recitations::getValue),
                            s.text("pose")?.let(Pose::valueOf),
                        )
                    },
                    l.text("note"),
                )
            }
            return Guide(root.getBoolean("reviewed"), root.getJSONArray("sources").strings(), lessons)
        }

        private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
        private fun JSONArray.strings() = (0 until length()).map(::getString)
        private fun JSONObject.text(key: String) = if (has(key)) getString(key) else null
    }
}
