package app.rafiq.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** La semaine du bilan va du vendredi au jeudi : le vendredi, on relit celle qui vient de finir. */
fun weekOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))

/** Objectifs proposés. [step] : combien de plus que la semaine passée ; [least] et [most] bornent la cible. Le nom est stocké en base : ne pas renommer. */
enum class GoalKind(val step: Int, val least: Int, val most: Int) {
    ON_TIME(5, 5, 35), VERSES(1, 3, 10), LESSONS(1, 2, 5), PRACTICE(1, 3, 7)
}

data class Goal(val kind: GoalKind, val target: Int)

/** [done] : ce qui a été fait la semaine passée. On propose à peine plus, ou un petit début. */
fun suggestedGoals(done: Map<GoalKind, Int>): List<Goal> {
    val goals = GoalKind.entries.map { Goal(it, ((done[it] ?: 0) + it.step).coerceIn(it.least, it.most)) }
    // En tête, le premier domaine encore vide ; sinon la prière, sauf si elle est déjà presque toute à l'heure.
    val first = goals.firstOrNull { (done[it.kind] ?: 0) == 0 }
        ?: goals.first { it.kind != GoalKind.ON_TIME || (done[it.kind] ?: 0) < 30 }
    return listOf(first) + (goals - first)
}
