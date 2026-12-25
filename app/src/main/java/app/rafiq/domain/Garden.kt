package app.rafiq.domain

import kotlin.math.pow

/** Ce qui pousse dans le jardin. [full] : nombre d'actes qui remplit cette partie d'un jardin. */
enum class Grove(val full: Int) {
    /** Les prières. */
    TREES(200),
    /** Les invocations et le zikr. */
    FLOWERS(80),
    /** Le Coran, lu et appris. */
    RIVER(60),
    /** Les leçons et les noms d'Allah : un chemin et ses lanternes. */
    LIGHTS(40),
    /** Les bonnes actions : le puits, le banc, le potager. */
    WORKS(40),
    /** Le jeûne : les palmiers dattiers. */
    PALMS(30),
}

/** Un jardin, avec le nombre d'actes qui a fait pousser chaque partie. */
data class Garden(val counts: Map<Grove, Int> = emptyMap()) {
    val isEmpty get() = counts.values.all { it == 0 }

    /** De 0 à 1. Les premiers actes se voient plus que les suivants. */
    fun grown(grove: Grove) = grown(grove, (counts[grove] ?: 0).toFloat())

    companion object {
        fun grown(grove: Grove, count: Float) = (count / grove.full).coerceIn(0f, 1f).pow(.6f)

        /**
         * Les jardins, du plus ancien au plus récent. Quand une partie est pleine, le lendemain ouvre un nouveau jardin.
         * Un jour sans rien ne change rien : le temps ne retire jamais ce qui a poussé.
         */
        fun all(days: Map<Long, Map<Grove, Int>>): List<Garden> {
            val gardens = mutableListOf(Garden())
            days.toSortedMap().values.forEach { day ->
                if (day.values.sum() == 0) return@forEach
                if (gardens.last().counts.any { (grove, n) -> n >= grove.full }) gardens += Garden()
                val counts = gardens.removeAt(gardens.lastIndex).counts
                gardens += Garden(Grove.entries.associateWith { (counts[it] ?: 0) + (day[it] ?: 0) })
            }
            return gardens
        }
    }
}
