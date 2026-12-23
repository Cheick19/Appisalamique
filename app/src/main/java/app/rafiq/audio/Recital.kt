package app.rafiq.audio

/**
 * Suit une récitation de plusieurs versets, entendue par morceaux : le service vocal s'arrête à chaque pause.
 * L'avancée est un texte d'un caractère par mot : « ? » pas encore dit, « 1 » reconnu, « 0 » passé sans être reconnu.
 */
class Recital(verses: List<String>, private val fatiha: Boolean) {
    private val byVerse = verses.map(WordMatcher::words)
    private val words = byVerse.flatten()

    /** Rang du premier mot de chaque verset, puis nombre total de mots. */
    val starts = byVerse.runningFold(0) { sum, verse -> sum + verse.size }

    val nothing = "?".repeat(words.size)

    /** Avancée après avoir entendu l'une des [hypotheses], qui sont des écritures possibles du même morceau. */
    fun hear(marks: String, hypotheses: List<String>): String {
        val next = next(marks)
        val verse = starts.last { it <= next }
        // On continue où l'on en était, ou on reprend le verset commencé pour se corriger.
        val best = hypotheses.flatMap { heard -> listOf(next, verse).distinct().map { it to found(it, heard) } }
            .maxByOrNull { (_, found) -> found.count { it } } ?: return marks
        val (from, found) = best
        val last = from + found.lastIndexOf(true)
        if (found.none { it }) return marks
        return String(CharArray(marks.length) { i ->
            when {
                i - from in found.indices && found[i - from] -> '1'
                i <= last && marks[i] == '?' -> '0'
                else -> marks[i]
            }
        })
    }

    fun next(marks: String) = marks.indexOfLast { it != '?' } + 1

    fun complete(marks: String) = next(marks) == words.size

    /** Nombre de versets entièrement passés. */
    fun versesDone(marks: String) = starts.count { it <= next(marks) } - 1

    private fun found(from: Int, heard: String): List<Boolean> {
        val said = opening(heard)
        val size = said.split(' ').size
        val found = WordMatcher.match(words.subList(from, minOf(words.size, from + size + 15)), said).toMutableList()
        // Un mot isolé, reconnu loin de l'endroit attendu, est sans doute un hasard : plus le saut est grand,
        // plus il faut de mots pour y croire.
        while (true) {
            val last = found.lastIndexOf(true)
            if (last < 0) return found
            var first = last
            var count = 0
            var i = last
            while (i >= 0 && first - i <= 3) { if (found[i]) { first = i; count++ }; i-- }
            val gap = first - (found.subList(0, first).lastIndexOf(true) + 1)
            if (count >= 1 + gap / 4) return found
            for (k in first..last) found[k] = false
        }
    }

    /** Sans les formules d'ouverture, qui ne font pas partie des versets. */
    private fun opening(heard: String): String {
        val text = heard.trim().replace(Regex("\\s+"), " ").replace(refuge, "")
        return (if (fatiha) text else text.replace(basmala, "")).trim()
    }

    private companion object {
        val refuge = Regex("^[أا]عوذ بالله( السميع العليم)? من الشيطان الرجيم")
        val basmala = Regex("^ ?بسم الله الرحم[اٰ]?ن الرحيم")
    }
}
