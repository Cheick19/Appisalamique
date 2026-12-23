package app.rafiq.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.time.LocalDate

data class DhikrStep(val text: Recitation?, val count: Int)

/** Un zikr, ou une série. [free] : aucun nombre n'est rapporté, on choisit le sien. */
data class Dhikr(
    val id: String, val title: String, val merit: String?, val source: String?, val steps: List<DhikrStep>, val free: Boolean,
) {
    val isSeries get() = steps.size > 1

    companion object {
        /** Compteur sans texte, pour tout autre zikr. */
        const val PLAIN = "libre"
        fun plain(title: String) = Dhikr(PLAIN, title, null, null, listOf(DhikrStep(null, 33)), true)
    }
}

data class DhikrGroup(val title: String, val items: List<Dhikr>)

/** Contenu dans assets/tasbih.json, textes dans assets/textes.json. */
data class Tasbih(val reviewed: Boolean, val groups: List<DhikrGroup>) {
    companion object {
        fun load(context: Context): Tasbih {
            val texts = context.recitations()
            val root = JSONObject(context.asset("tasbih.json"))
            return Tasbih(root.getBoolean("reviewed"), root.getJSONArray("groups").objects().map { g ->
                DhikrGroup(g.getString("title"), g.getJSONArray("items").objects().map { d ->
                    Dhikr(
                        d.getString("id"), d.getString("title"), d.getString("merit"), d.getString("source"),
                        d.getJSONArray("steps").objects().map { DhikrStep(texts.getValue(it.getString("recite")), it.getInt("count")) },
                        d.optBoolean("free"),
                    )
                })
            })
        }
    }
}

/** Ce qui a été compté aujourd'hui. Reste sur le téléphone, et repart de zéro le lendemain. */
class TasbihStore(context: Context) {
    private val saved = context.getSharedPreferences("tasbih", Context.MODE_PRIVATE)

    fun count(id: String, day: LocalDate) = if (saved.getLong("jour_$id", 0) == day.toEpochDay()) saved.getInt("compte_$id", 0) else 0

    fun setCount(id: String, day: LocalDate, count: Int) = saved.edit { putLong("jour_$id", day.toEpochDay()); putInt("compte_$id", count) }

    /** 0 : sans fin. */
    fun target(id: String, default: Int) = saved.getInt("cible_$id", default)

    fun setTarget(id: String, target: Int) = saved.edit { putInt("cible_$id", target) }

    var vibrate
        get() = saved.getBoolean("vibrer", true)
        set(value) = saved.edit { putBoolean("vibrer", value) }
}

/** Avancée dans une série : [step] vaut le nombre d'étapes une fois tout dit. */
data class SeriesPlace(val step: Int = 0, val count: Int = 0) {
    fun add(sizes: List<Int>): SeriesPlace = when {
        step >= sizes.size -> this
        count + 1 < sizes[step] -> copy(count = count + 1)
        else -> SeriesPlace(step + 1)
    }

    fun minus(sizes: List<Int>): SeriesPlace = when {
        count > 0 -> copy(count = count - 1)
        step > 0 -> SeriesPlace(step - 1, sizes[step - 1] - 1)
        else -> this
    }
}

/** Compte affiché dans le tour en cours : après 33, le suivant repart à 1. */
fun inRound(count: Int, target: Int) = if (target == 0 || count == 0) count else (count - 1) % target + 1
