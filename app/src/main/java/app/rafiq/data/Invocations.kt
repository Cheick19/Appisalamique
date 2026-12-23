package app.rafiq.data

import android.content.Context
import org.json.JSONObject

data class Invocation(
    val text: Recitation,
    val repeat: Int,
    val hint: String?,
    val source: String,
    val essential: Boolean,
)

data class InvocationSet(val id: String, val title: String, val summary: String, val items: List<Invocation>)

/** Contenu dans assets/invocations.json, textes dans assets/textes.json. */
data class Invocations(val reviewed: Boolean, val sources: List<String>, val sets: List<InvocationSet>) {
    companion object {
        fun load(context: Context): Invocations {
            val texts = context.recitations()
            val root = JSONObject(context.asset("invocations.json"))
            val sets = root.getJSONArray("sets").objects().map { s ->
                InvocationSet(
                    s.getString("id"), s.getString("title"), s.getString("summary"),
                    s.getJSONArray("items").objects().map {
                        val text = texts.getValue(it.getString("recite"))
                        Invocation(
                            text, it.getInt("repeat"), it.text("hint"), it.text("source") ?: text.source,
                            it.optBoolean("essential"),
                        )
                    },
                )
            }
            return Invocations(root.getBoolean("reviewed"), root.getJSONArray("sources").strings(), sets)
        }
    }
}
