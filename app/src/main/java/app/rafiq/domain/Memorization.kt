package app.rafiq.domain

import java.time.LocalDate

/** Comment s'est passée une récitation de mémoire. */
enum class Recall { AGAIN, HESITANT, GOOD }

/**
 * Sourate en cours de mémorisation. [verses] : versets sus depuis le début.
 * [level] : récitations réussies ; [review] : prochaine révision, null tant que la sourate n'est pas entière.
 */
data class Memo(val surah: Int, val verses: Int = 0, val level: Int = 0, val review: LocalDate? = null) {
    fun isDue(today: LocalDate) = review != null && review <= today

    /** Le verset [n] est su. Une fois la sourate entière, on la récite le jour même. */
    fun learned(n: Int, count: Int, today: LocalDate): Memo {
        val known = maxOf(verses, n)
        return copy(verses = known, review = review ?: today.takeIf { known == count })
    }

    /** Les révisions s'espacent quand la récitation est sûre et se rapprochent sinon. */
    fun recited(recall: Recall, today: LocalDate): Memo {
        // Réciter en avance ne fait pas sauter d'étape.
        if (recall == Recall.GOOD && !isDue(today)) return this
        val next = when (recall) {
            Recall.GOOD -> (level + 1).coerceAtMost(DAYS.size)
            Recall.HESITANT -> level.coerceAtLeast(1)
            Recall.AGAIN -> 1
        }
        return copy(level = next, review = today.plusDays(DAYS[next - 1]))
    }

    companion object { val DAYS = listOf<Long>(1, 3, 7, 14, 30) }
}
