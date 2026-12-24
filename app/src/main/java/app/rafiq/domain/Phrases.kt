package app.rafiq.domain

/** Un morceau d'un texte à apprendre, en arabe et en phonétique. */
data class Phrase(val arabic: String, val phonetic: String) {
    /** Les mots seuls, sans ponctuation, pour le micro. */
    val words get() = arabic.replace(Regex("[،.؛]"), "")
}

/** Coupe un texte selon [parts], nombre de mots arabes et phonétiques de chaque morceau ; vide : d'un seul tenant. */
fun phrases(arabic: String, phonetic: String, parts: List<Pair<Int, Int>>): List<Phrase> {
    // Le signe de fin de verset n'est pas un mot à dire.
    fun phrase(a: List<String>, p: List<String>) = Phrase(a.filter { it != "\u06DD" }.joinToString(" "), p.joinToString(" "))
    val a = arabic.split(Regex("\\s+"))
    val p = phonetic.split(Regex("\\s+"))
    if (parts.isEmpty()) return listOf(phrase(a, p))
    var i = 0
    var j = 0
    return parts.map { (x, y) -> phrase(a.subList(i, i + x), p.subList(j, j + y)).also { i += x; j += y } }
}
