package app.rafiq.domain

/** Zakat sur l'argent, l'or et les marchandises (Risala 25.03 à 25.08). Les montants sont dans la monnaie de l'utilisateur. */
data class Zakat(val base: Double, val threshold: Double) {
    val isDue get() = base >= threshold
    val amount get() = if (isDue) base * RATE else 0.0

    companion object {
        /** 20 dinars de 4,25 g. */
        const val GOLD_GRAMS = 85
        const val RATE = 0.025

        /** null tant que le prix de l'or manque : sans lui, le seuil est inconnu. */
        fun of(goldPrice: Double?, money: Double, metals: Double, goods: Double, debts: Double): Zakat? =
            if (goldPrice == null || goldPrice <= 0) null
            else Zakat((money + metals + goods - debts).coerceAtLeast(0.0), goldPrice * GOLD_GRAMS)
    }
}
