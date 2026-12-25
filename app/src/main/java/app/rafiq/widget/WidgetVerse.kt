package app.rafiq.widget

import android.content.Context
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import app.rafiq.data.Quran
import app.rafiq.data.VersePlace
import java.time.LocalDate

/** Un verset tel quel : texte de Tanzil et traduction de QuranEnc, sans coupure. */
data class WidgetVerse(val place: VersePlace, val surah: String, val arabic: String, val french: String)

object VerseOfDay {
    /** Versets courts, qui se comprennent seuls et dont la traduction n'a pas de note : le widget ne peut pas en montrer. */
    val places = listOf(
        2 to 153, 3 to 31, 4 to 110, 7 to 23, 9 to 51, 9 to 119, 10 to 62, 14 to 40, 16 to 18, 16 to 97, 16 to 128, 17 to 53, 21 to 107,
        23 to 118, 28 to 24, 29 to 69, 31 to 18, 33 to 41, 33 to 56, 35 to 15, 41 to 34, 42 to 19, 49 to 10, 51 to 56, 63 to 9, 93 to 5, 94 to 6, 99 to 7,
    ).map { (surah, verse) -> VersePlace(surah, verse) }

    fun place(day: LocalDate) = places[Math.floorMod(day.toEpochDay(), places.size)]

    /** Lire tout le Coran pour un verset est lent : on garde celui du jour, jusqu'à la prochaine version de l'application. */
    suspend fun load(context: Context, day: LocalDate): WidgetVerse {
        val place = place(day)
        val saved = context.getSharedPreferences("widget", Context.MODE_PRIVATE)
        val version = PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
        val key = "$version ${place.surah}:${place.verse}"
        if (saved.getString("cle", null) == key)
            return WidgetVerse(place, saved.getString("sourate", "")!!, saved.getString("arabe", "")!!, saved.getString("sens", "")!!)
        val quran = Quran.load(context)
        val verse = WidgetVerse(
            place, quran.surah(place.surah).name, quran.verses(place.surah).list[place.verse - 1], quran.meanings(place.surah)[place.verse - 1].text,
        )
        saved.edit { putString("cle", key); putString("sourate", verse.surah); putString("arabe", verse.arabic); putString("sens", verse.french) }
        return verse
    }
}
