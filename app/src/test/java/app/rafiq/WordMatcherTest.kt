package app.rafiq

import app.rafiq.audio.WordMatcher
import org.junit.Assert.assertEquals
import org.junit.Test

class WordMatcherTest {
    private fun marks(verse: String, vararg heard: String) =
        WordMatcher.match(verse, heard.toList()).joinToString("") { if (it) "1" else "0" }

    @Test fun `quranic spelling is matched to everyday spelling`() {
        assertEquals("1111", marks("ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَـٰلَمِينَ", "الحمد لله رب العالمين"))
        assertEquals("111", marks("مَـٰلِكِ يَوْمِ ٱلدِّينِ", "مالك يوم الدين"))
        assertEquals("111", marks("مَـٰلِكِ يَوْمِ ٱلدِّينِ", "ملك يوم الدين"))
        assertEquals("1", marks("يَـٰٓأَيُّهَا", "يا أيها"))
        assertEquals("1", marks("ٱلصَّلَوٰةَ", "الصلاة"))
        assertEquals("1", marks("سَوَّىٰهَا", "سواها"))
        assertEquals("1", marks("ٱلَّيْلِ", "الليل"))
    }

    @Test fun `one wrong letter is noticed`() {
        assertEquals("0", marks("قُلْ", "قال"))
        assertEquals("0", marks("قُلْ", "كل"))
        assertEquals("01", marks("ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ", "الرهمن الرحيم"))
        assertEquals("0", marks("ٱلرَّحِيمِ", "الرجيم"))
        assertEquals("0", marks("ٱلرَّاجِفَةُ", "الرادفة"))
    }

    @Test fun `missing, added and reordered words`() {
        assertEquals("1011", marks("قُلْ هُوَ ٱللَّهُ أَحَدٌ", "قل الله أحد"))
        assertEquals("1111", marks("قُلْ هُوَ ٱللَّهُ أَحَدٌ", "بسم الله الرحمن الرحيم قل هو هو الله أحد"))
        assertEquals("0000", marks("قُلْ هُوَ ٱللَّهُ أَحَدٌ", "السلام عليكم"))
        assertEquals("0000", marks("قُلْ هُوَ ٱللَّهُ أَحَدٌ"))
        assertEquals("1111", marks("قُلْ هُوَ ٱللَّهُ أَحَدٌ", "هو الله", "قل هو الله أحد"))
    }
}
