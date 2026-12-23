package app.rafiq.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Retrouve le début et la fin de chaque verset dans une récitation. Les versets finissent sur un silence,
 * et leur durée suit la longueur de leur texte : on cherche les silences qui respectent le mieux les deux.
 * Un verset long contient aussi des pauses : le résultat est approché.
 */
object VerseAligner {
    /** Durée d'une mesure de volume, en ms. */
    const val WINDOW = 25
    private const val NONE = Float.MAX_VALUE
    private val letters = Regex("[\u0621-\u064A\u0671]")
    private val vowels = Regex("[\u064B-\u0650\u0652\u0670]")

    /** Longueur parlée d'un texte : lettres, doublements et allongements. */
    fun weight(text: String): Float = text.split(' ').sumOf { word ->
        val count = letters.findAll(word).count()
        val long = word.count { it == '\u0653' }
        // Les lettres isolées en tête de certaines sourates se disent par leur nom, très allongé.
        if (long > 0 && !vowels.containsMatchIn(word)) 8.0 * count
        else count + 1.5 * (long + word.count { it == '\u0670' }) + word.count { it == '\u0651' }
    }.toFloat()

    /**
     * [levels] : volume en dB de chaque fenêtre. [verses] : textes dans l'ordre. [opening] : formule dite avant
     * le premier verset. [mayStart] : la récitation peut commencer directement par le premier verset.
     */
    fun align(levels: FloatArray, verses: List<String>, opening: String, mayStart: Boolean = false): List<LongRange>? {
        if (levels.isEmpty()) return null
        val pauses = pauses(levels).toMutableList()
        val duration = levels.size * WINDOW / 1000f
        var first = 0f
        var end = duration
        pauses.firstOrNull()?.takeIf { it.first < .1f }?.let { first = it.second; pauses.removeAt(0) }
        pauses.lastOrNull()?.takeIf { it.second > duration - .1f }?.let { end = it.first; pauses.removeAt(pauses.lastIndex) }
        if (mayStart) pauses.add(0, first to first)

        val starts = floatArrayOf(first) + pauses.map { it.second }
        val ends = pauses.map { it.first }.toFloatArray() + end
        val gain = FloatArray(ends.size) { i -> -4 * if (i < pauses.size) min(pauses[i].second - pauses[i].first, 1f) else 1f }
        if (ends.size <= verses.size) return null

        val weights = verses.map(::weight)
        var rate = .27f
        var found: IntArray? = null
        for (turn in 0 until 4) {
            found = search(starts, ends, gain, weights, rate, weight(opening), mayStart) ?: return null
            val spoken = verses.indices.sumOf { (ends[found[it + 1]] - starts[found[it] + 1]).toDouble() }.toFloat()
            val next = spoken / weights.sum()
            if (abs(next - rate) < .003f) break
            rate = next
        }
        val cut = found ?: return null
        return verses.indices.map { k ->
            val before = ends[cut[k]]
            val after = if (k < verses.lastIndex) starts[cut[k + 1] + 1] else duration
            val from = max(before + .1f, starts[cut[k] + 1] - .15f)
            val to = min(after - .1f, ends[cut[k + 1]] + .35f)
            (from * 1000).toLong()..(to * 1000).toLong()
        }
    }

    /** Indices des silences choisis : la fin de l'ouverture, puis la fin de chaque verset. */
    private fun search(
        starts: FloatArray, ends: FloatArray, gain: FloatArray, weights: List<Float>, rate: Float, opening: Float, mayStart: Boolean,
    ): IntArray? {
        val n = ends.size
        var cost = FloatArray(n) { j ->
            val d = ends[j] - starts[0]
            if (mayStart && j == 0) 3f
            else if (d in 3f..16f) 8 * square(ln(max(d / (rate * opening), 1f))) + gain[j]
            else NONE
        }
        val back = weights.map { w ->
            val next = FloatArray(n) { NONE }
            val from = IntArray(n)
            for (i in 0 until n - 1) {
                if (cost[i] == NONE) continue
                for (j in i + 1 until n) {
                    val ratio = (ends[j] - starts[i + 1]) / (rate * w)
                    if (ratio < .35f) continue
                    if (ratio > 3.5f) break
                    val c = cost[i] + square(ln(ratio) / .16f) / 2 + gain[j]
                    if (c < next[j]) { next[j] = c; from[j] = i }
                }
            }
            cost = next
            from
        }
        if (cost.last() == NONE) return null
        val path = IntArray(weights.size + 1)
        path[weights.size] = n - 1
        for (k in weights.indices.reversed()) path[k] = back[k][path[k + 1]]
        return path
    }

    /** Silences d'au moins un quart de seconde, par rapport au volume habituel du récitateur. */
    private fun pauses(levels: FloatArray): List<Pair<Float, Float>> {
        val floor = levels.sortedArray()[levels.size / 2] - 16
        val found = mutableListOf<Pair<Float, Float>>()
        var start = -1
        for (k in 0..levels.size) {
            val quiet = k < levels.size && levels[k] < floor
            if (quiet && start < 0) start = k
            if (!quiet && start >= 0) {
                if ((k - start) * WINDOW >= 250) found += start * WINDOW / 1000f to k * WINDOW / 1000f
                start = -1
            }
        }
        return found
    }

    private fun square(x: Float) = x * x
}
