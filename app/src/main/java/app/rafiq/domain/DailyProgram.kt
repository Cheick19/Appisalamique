package app.rafiq.domain

import androidx.annotation.StringRes
import app.rafiq.R
import java.time.DayOfWeek
import java.time.LocalDate

enum class Moment(@StringRes val label: Int) {
    MORNING(R.string.moment_morning),
    DAY(R.string.moment_day),
    EVENING(R.string.moment_evening),
    NIGHT(R.string.moment_night),
}

/**
 * Actes proposés dans le programme du jour. Chaque acte porte sa source.
 * Tout ajout ou changement ici doit passer par docs/RELECTURE.md.
 * Le nom des entrées est stocké en base : ne pas les renommer.
 */
enum class Act(val moment: Moment, @StringRes val title: Int, @StringRes val source: Int) {
    FAST_RAMADAN(Moment.MORNING, R.string.act_fast_ramadan, R.string.src_fast_ramadan),
    ZAKAT_FITR(Moment.MORNING, R.string.act_zakat_fitr, R.string.src_zakat_fitr),
    EID_PRAYER(Moment.MORNING, R.string.act_eid, R.string.src_eid),
    MORNING_ADHKAR(Moment.MORNING, R.string.act_morning_adhkar, R.string.src_adhkar),
    DUHA(Moment.MORNING, R.string.act_duha, R.string.src_duha),
    FRIDAY_GHUSL(Moment.MORNING, R.string.act_ghusl, R.string.src_ghusl),
    FAST_ARAFAH(Moment.MORNING, R.string.act_fast_arafah, R.string.src_fast_arafah),
    FAST_ASHURA(Moment.MORNING, R.string.act_fast_ashura, R.string.src_fast_ashura),
    FAST_WHITE_DAY(Moment.MORNING, R.string.act_fast_white, R.string.src_fast_white),
    FAST_WEEKLY(Moment.MORNING, R.string.act_fast_weekly, R.string.src_fast_weekly),
    FAST_SHAWWAL(Moment.MORNING, R.string.act_fast_shawwal, R.string.src_fast_shawwal),
    FRIDAY_KAHF(Moment.DAY, R.string.act_kahf, R.string.src_kahf),
    FRIDAY_SALAT_NABI(Moment.DAY, R.string.act_salat_nabi, R.string.src_salat_nabi),
    QURAN(Moment.DAY, R.string.act_quran, R.string.src_quran),
    FAMILY(Moment.EVENING, R.string.act_family, R.string.src_family),
    EVENING_ADHKAR(Moment.EVENING, R.string.act_evening_adhkar, R.string.src_adhkar),
    TARAWIH(Moment.NIGHT, R.string.act_tarawih, R.string.src_tarawih),
    LAYLAT_QADR(Moment.NIGHT, R.string.act_qadr, R.string.src_qadr),
    WITR(Moment.NIGHT, R.string.act_witr, R.string.src_witr),
    SLEEP(Moment.NIGHT, R.string.act_sleep, R.string.src_sleep),

    // Étapes du chemin du jour, affichées à part du programme.
    LEARN_SURAH(Moment.DAY, R.string.act_learn_surah, R.string.src_learn_surah),
    LEARN_LESSON(Moment.EVENING, R.string.act_learn_lesson, R.string.src_learn_lesson),
    PRACTICE(Moment.MORNING, R.string.act_practice, R.string.src_practice),
    WEEK_REVIEW(Moment.MORNING, R.string.act_week, R.string.src_week),
}

object DailyProgram {
    fun of(date: LocalDate, hijri: Hijri, profile: Profile): List<Act> = buildSet {
        add(Act.QURAN)
        add(Act.SLEEP)
        if (hijri.isRamadan) { add(Act.FAST_RAMADAN); add(Act.TARAWIH) }
        // Les dix dernières nuits : la nuit du 21 est celle qui suit le vingtième jour.
        if (hijri.isRamadan && hijri.day >= 20) add(Act.LAYLAT_QADR)
        if (hijri.isEidFitr || (hijri.isRamadan && hijri.day >= 28)) add(Act.ZAKAT_FITR)
        if (hijri.isEidFitr || hijri.isEidAdha) add(Act.EID_PRAYER)
        if (date.dayOfWeek == DayOfWeek.FRIDAY) { add(Act.FRIDAY_GHUSL); add(Act.FRIDAY_SALAT_NABI) }
        if (profile == Profile.PARENT) add(Act.FAMILY)

        // Un nouveau musulman commence par l'essentiel : le programme reste volontairement court.
        if (profile != Profile.NEW_MUSLIM) {
            add(Act.MORNING_ADHKAR)
            add(Act.EVENING_ADHKAR)
            add(Act.WITR)
            if (date.dayOfWeek == DayOfWeek.FRIDAY) add(Act.FRIDAY_KAHF)
            voluntaryFast(date, hijri)?.let(::add)
        }
        if (profile == Profile.REGULAR) add(Act.DUHA)
    }.sortedBy { it.ordinal }

    private fun voluntaryFast(date: LocalDate, h: Hijri): Act? = when {
        h.isRamadan || h.isFastingForbidden -> null
        h.month == 12 && h.day == 9 -> Act.FAST_ARAFAH
        h.month == 1 && h.day in 9..10 -> Act.FAST_ASHURA
        h.day in 13..15 -> Act.FAST_WHITE_DAY
        date.dayOfWeek == DayOfWeek.MONDAY || date.dayOfWeek == DayOfWeek.THURSDAY -> Act.FAST_WEEKLY
        h.month == 10 -> Act.FAST_SHAWWAL
        else -> null
    }
}
