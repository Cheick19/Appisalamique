package app.rafiq.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Scènes animées du tasbih, chacune pour une famille de textes de textes.json. Le lien est expliqué dans docs/RELECTURE.md.
 * Jamais de silhouette ([BURDEN], [CLIMB]) pour les paroles d'un prophète : on croirait le voir. */
enum class Story(vararg texts: String) {
    /** Demander pardon : le sac qui s'allège. */
    BURDEN("astaghfirullah", "istighfar_court", "rabbi_ghfir", "istighfar", "afuw", "q_amanna", "q_ikhwan"),
    /** Gloire et louange : l'écume se retire. */
    SEA("tasbih"),
    /** Paroles qui pèsent : la balance penche. */
    BALANCE("deux_paroles", "hamd", "adada"),
    /** Gloire à Allah, prière sur le Prophète ﷺ : le ciel s'emplit de lumières. */
    SKY("subhan", "salat_courte"),
    /** La bonne parole, et ce que l'on transmet aux siens : l'arbre pousse. */
    TREE("la_ilaha", "tahlil", "q_salat", "q_zakariya", "q_famille", "q_parents"),
    /** Demander miséricorde et bienfaits : la pluie sur la terre sèche. */
    RAIN("q_irham", "q_faqir", "q_ayyub", "halal", "ighfir_warham", "zawal", "hayy_qayyum", "rahmataka", "q_taqabbal", "q_zalamna", "q_parents_pardon"),
    /** Peur, détresse, protection : la tempête se calme. */
    STORM("yunus", "hamm", "karb", "hasbuna", "allahu_rabbi", "q_tawakkul", "q_kahf", "q_hamazat", "q_jahannam", "jannah"),
    /** Science, guidée et cœur : les lanternes s'allument. */
    LANTERNS("q_ilm", "ilm_nafi", "q_nur", "q_tuzigh", "muqallib", "huda", "taqwa", "ainni"),
    /** Allah est le plus grand, force et fermeté : gravir la montagne. */
    CLIMB("akbar", "hawla", "q_thabbit", "rida"),
    /** Le jour qui vient : le soleil se lève. */
    SUNRISE("quatre_paroles", "rabbana_atina", "aslih", "q_sadri");

    val texts = texts.toSet()
}

/** [name] : zikr écrit par l'utilisateur, sans texte dans l'application. */
data class DhikrStep(val text: Recitation?, val count: Int, val name: String? = null) {
    val title get() = text?.title ?: name.orEmpty()
    /** Scène liée au sens du texte. Trop peu de fois, on n'aurait pas le temps de la voir. */
    val story get() = if (count < 10) null else text?.let { t -> Story.entries.firstOrNull { t.id in it.texts } }
}

/**
 * Un zikr, ou une série.
 * [free] : aucun nombre n'est rapporté, on choisit le sien.
 * [daily] : série longue, reprise où on l'a laissée le même jour.
 */
data class Dhikr(
    val id: String, val title: String, val merit: String?, val source: String?, val steps: List<DhikrStep>,
    val free: Boolean = false, val daily: Boolean = false,
) {
    val isSeries get() = steps.size > 1 || id == WIRD

    companion object {
        /** Compteur sans texte, pour tout autre zikr. */
        const val PLAIN = "libre"
        /** Wird composé par l'utilisateur. */
        const val WIRD = "mon_wird"
        fun plain(title: String) = Dhikr(PLAIN, title, null, null, listOf(DhikrStep(null, 33)), free = true)
        fun wird(title: String, steps: List<DhikrStep>) = Dhikr(WIRD, title, null, null, steps, daily = true)
    }
}

data class DhikrGroup(val title: String, val items: List<Dhikr>)

/** Contenu dans assets/tasbih.json, textes dans assets/textes.json. */
data class Tasbih(val reviewed: Boolean, val groups: List<DhikrGroup>, val texts: Map<String, Recitation>) {
    companion object {
        fun load(context: Context): Tasbih {
            val texts = context.recitations()
            val root = JSONObject(context.asset("tasbih.json"))
            return Tasbih(root.getBoolean("reviewed"), root.getJSONArray("groups").objects().map { g ->
                DhikrGroup(g.getString("title"), g.getJSONArray("items").objects().map { d ->
                    Dhikr(
                        d.getString("id"), d.getString("title"), d.getString("merit"), d.getString("source"),
                        d.getJSONArray("steps").objects().map { DhikrStep(texts.getValue(it.getString("recite")), it.getInt("count")) },
                        d.optBoolean("free"), d.optBoolean("daily"),
                    )
                })
            }, texts)
        }
    }
}

/** Ce qui a été compté aujourd'hui. Reste sur le téléphone, et repart de zéro le lendemain. */
class TasbihStore(context: Context) {
    private val saved = context.getSharedPreferences("tasbih", Context.MODE_PRIVATE)

    fun count(id: String, day: LocalDate) = if (saved.getLong("jour_$id", 0) == day.toEpochDay()) saved.getInt("compte_$id", 0) else 0

    fun setCount(id: String, day: LocalDate, count: Int) = saved.edit { putLong("jour_$id", day.toEpochDay()); putInt("compte_$id", count) }

    fun place(id: String, day: LocalDate) = SeriesPlace(if (saved.getLong("jour_$id", 0) == day.toEpochDay()) saved.getInt("etape_$id", 0) else 0, count(id, day))

    fun setPlace(id: String, day: LocalDate, place: SeriesPlace) {
        setCount(id, day, place.count)
        saved.edit { putInt("etape_$id", place.step) }
    }

    /** 0 : sans fin. */
    fun target(id: String, default: Int) = saved.getInt("cible_$id", default)

    fun setTarget(id: String, target: Int) = saved.edit { putInt("cible_$id", target) }

    fun wird(texts: Map<String, Recitation>): List<DhikrStep> =
        JSONArray(saved.getString("mon_wird", "[]")).objects().mapNotNull { o ->
            val name = o.optString("name").ifEmpty { null }
            val text = texts[o.optString("recite")]
            if (name == null && text == null) null else DhikrStep(text, o.getInt("count"), name)
        }

    /** Changer le wird le fait repartir du début. */
    fun setWird(steps: List<DhikrStep>) = saved.edit {
        putString("mon_wird", JSONArray(steps.map { JSONObject().put("recite", it.text?.id).put("name", it.name).put("count", it.count) }).toString())
        remove("jour_${Dhikr.WIRD}")
    }

    /** Animations calmes : rien ne tombe et rien ne bouge seul. */
    var calm
        get() = saved.getBoolean("calme", false)
        set(value) = saved.edit { putBoolean("calme", value) }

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

/** Perles sur le fil. Un grand nombre se fait en plusieurs passages égaux : 100 = 4 × 25. */
fun beads(size: Int): Int = when {
    size <= 0 -> 33
    size <= 34 -> size
    else -> (33 downTo 10).firstOrNull { size % it == 0 } ?: 33
}
