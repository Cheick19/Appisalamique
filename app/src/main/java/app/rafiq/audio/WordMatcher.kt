package app.rafiq.audio

/**
 * Compare les mots entendus par le téléphone, écrits en arabe courant, aux mots d'un verset en écriture coranique.
 * Cela dit quels mots ont été reconnus ; ni les voyelles brèves ni le tajwid ne s'y voient.
 */
object WordMatcher {
    /** Une lettre du verset : [accepted] sont les façons de l'écrire, [optional] si l'arabe courant peut l'omettre. */
    private class Letter(val accepted: String, val optional: Boolean = false)

    /** Mots du verset, sans les signes de pause isolés. */
    fun words(verse: String): List<String> = verse.split(' ', '\u00A0').filter { w -> w.any { it.isLetter() } }

    /** Pour chaque mot du verset, s'il a été reconnu dans la meilleure des [hypotheses]. */
    fun match(verse: String, hypotheses: List<String>): List<Boolean> {
        val expected = words(verse)
        return hypotheses.map { align(expected, it) }.maxByOrNull { found -> found.count { it } }
            ?: List(expected.size) { false }
    }

    fun match(expected: List<String>, heard: String): List<Boolean> = align(expected, heard)

    /** Plus grand nombre de mots reconnus dans l'ordre ; un mot coranique peut s'écrire en deux, et l'inverse. */
    private fun align(expected: List<String>, heard: String): List<Boolean> {
        val said = heard.split(Regex("\\s+")).map(::plain).filter { it.isNotEmpty() }
        val letters = expected.map(::letters)
        val n = expected.size
        val m = said.size
        val best = Array(n + 1) { IntArray(m + 1) }
        val step = Array(n + 1) { arrayOfNulls<Pair<Int, Int>>(m + 1) }
        for (i in 0..n) for (j in 0..m) {
            if (i == 0 && j == 0) continue
            best[i][j] = -1
            fun offer(di: Int, dj: Int, gain: Int) {
                if (i < di || j < dj) return
                val score = best[i - di][j - dj] + gain
                if (score > best[i][j]) { best[i][j] = score; step[i][j] = di to dj }
            }
            offer(1, 0, 0)
            offer(0, 1, 0)
            if (i > 0 && j > 0 && same(letters[i - 1], said[j - 1])) offer(1, 1, 1)
            if (i > 0 && j > 1 && same(letters[i - 1], said[j - 2] + said[j - 1])) offer(1, 2, 1)
            if (i > 1 && j > 0 && same(letters[i - 2] + letters[i - 1], said[j - 1])) offer(2, 1, 2)
        }
        val found = MutableList(n) { false }
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            val (di, dj) = step[i][j]!!
            if (di > 0 && dj > 0) for (k in 1..di) found[i - k] = true
            i -= di
            j -= dj
        }
        return found
    }

    /** Aucune lettre d'écart : une seule suffit à changer le sens. */
    private fun same(expected: List<Letter>, said: String): Boolean {
        var row = IntArray(said.length + 1) { it }
        for (letter in expected) {
            val next = IntArray(said.length + 1)
            val skip = if (letter.optional) 0 else 1
            next[0] = row[0] + skip
            for (k in 1..said.length) next[k] = minOf(
                row[k] + skip, next[k - 1] + 1, row[k - 1] + if (said[k - 1] in letter.accepted) 0 else 1,
            )
            row = next
        }
        return row.last() == 0
    }

    private fun plain(word: String) = buildString {
        for (c in word) when (c) {
            'أ', 'إ', 'آ', 'ٱ' -> append('ا')
            'ى' -> append('ي')
            'ة' -> append('ه')
            'ء' -> Unit
            in 'ا'..'غ', in 'ف'..'ي' -> append(c)
        }
    }

    private fun letters(word: String): List<Letter> = buildList {
        word.forEachIndexed { i, c ->
            val marks = word.drop(i + 1).takeWhile { !it.isLetter() || it == TATWEEL || it in SMALL }
            val dagger = DAGGER in marks.substringBefore(TATWEEL)
            when (c) {
                'أ', 'إ', 'آ', 'ٱ', 'ا' -> add(Letter("ا", optional = SILENT in marks))
                // Un « و » ou un « ى » qui porte un petit alif se prononce « a » long.
                'و' -> add(if (dagger) Letter("اوي") else Letter("و"))
                'ى' -> add(if (dagger) Letter("اي") else Letter("ي"))
                'ة' -> add(Letter("هت"))
                'ء', HAMZA -> add(Letter("اوي", optional = true))
                DAGGER -> if (i == 0 || word[i - 1] !in "وى") add(Letter("ا", optional = true))
                SMALL_WAW -> add(Letter("و", optional = true))
                SMALL_YEH, SMALL_HIGH_YEH -> add(Letter("ي", optional = true))
                in 'ا'..'غ', in 'ف'..'ي' -> {
                    add(Letter(c.toString()))
                    // « السموات » s'écrit « السماوات » en arabe courant.
                    if (c == 'م' && "سموات" in plain(word)) add(Letter("ا", optional = true))
                    if (c == 'ل' && SHADDA in marks) add(Letter("ل", optional = true))
                }
            }
        }
    }

    private const val TATWEEL = '\u0640'
    private const val SHADDA = '\u0651'
    private const val HAMZA = '\u0654'
    private const val DAGGER = '\u0670'
    private const val SILENT = '\u06DF'
    private const val SMALL_WAW = '\u06E5'
    private const val SMALL_YEH = '\u06E6'
    private const val SMALL_HIGH_YEH = '\u06E7'
    private const val SMALL = "$SMALL_WAW$SMALL_YEH"
}
