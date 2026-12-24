package app.rafiq

import androidx.test.core.app.ApplicationProvider
import app.rafiq.audio.Speech
import app.rafiq.audio.WordMatcher
import app.rafiq.data.TextMemoRow
import app.rafiq.data.recitations
import app.rafiq.domain.phrases
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LearnTest {
    private val app = ApplicationProvider.getApplicationContext<RafiqApp>()
    private val texts = app.recitations()

    @Test fun phrasesKeepEveryWord() = texts.values.forEach { r ->
        assertTrue(r.id, r.phrases.isNotEmpty())
        assertEquals(r.id, r.arabic.replace(" \u06DD", "").split(Regex("\\s+")), r.phrases.flatMap { it.arabic.split(" ") })
        assertEquals(r.id, r.phonetic.split(Regex("\\s+")), r.phrases.flatMap { it.phonetic.split(" ") })
        r.phrases.forEach { assertTrue("${r.id} : ${it.arabic}", it.arabic.split(" ").size <= 13 && WordMatcher.words(it.words).isNotEmpty()) }
    }

    @Test fun phrasesFollowTheVerses() {
        assertEquals(listOf("un deux", "trois"), phrases("a b \u06DD c", "un deux trois", listOf(3 to 2, 1 to 1)).map { it.phonetic })
        assertEquals("c", phrases("a b \u06DD c", "un deux trois", listOf(3 to 2, 1 to 1))[1].arabic)
    }

    /** Récités tels quels, tous les mots de chaque invocation doivent être reconnus. */
    @Test fun microphoneKnowsTheWords() = texts.values.filter { !it.isQuran }.forEach { r ->
        r.phrases.forEach { p ->
            val said = p.words.filter { it.isLetter() || it == ' ' }
            assertTrue("${r.id} : $said", WordMatcher.match(p.words, listOf(said)).all { it })
        }
    }

    @Test fun microphoneAcceptsCommonSpelling() {
        assertTrue(WordMatcher.match("رَبُّ السَّمَوَاتِ", listOf("رب السماوات")).all { it })
        assertEquals(listOf(true, false), WordMatcher.match("رَبُّ السَّمَوَاتِ", listOf("رب السماء")))
    }

    @Test fun spokenFormStopsLikeTheReciters() {
        assertEquals("قَدِيرْ", Speech.spokenForm("قَدِيرٌ"))
        assertEquals("لَهْ، لَهُ الْمُلْكْ", Speech.spokenForm("لَهُ، لَهُ الْمُلْكُ"))
        assertEquals("نَافِعَا، وَرِزْقًا طَيِّبَا", Speech.spokenForm("نَافِعًا، وَرِزْقًا طَيِّبًا"))
        assertEquals("حَسَنَة ", Speech.spokenForm("حَسَنَةً"))
        assertEquals("وَتُبْ عَلَيَّ", Speech.spokenForm("وَتُبْ عَلَيَّ"))
        assertTrue(Speech.spokenForm("مِنْ كُلِّ شَرٍّ").let { it.length == "مِنْ كُلِّ شَرٍّ".length && it.trim().endsWith("\u0651") })
        texts.values.forEach { r -> assertEquals(r.id, r.arabic.length, Speech.spokenForm(r.arabic).length) }
    }

    /** Le Coran vient toujours d'un récitateur : sourate, passage enregistré, ou verset de sa sourate. */
    @Test fun quranNeverSpokenByThePhone() {
        texts.values.filter { r -> r.arabic.any { it in "\u0671\u06E1\u06DD" } }.forEach { assertTrue(it.id, it.isQuran) }
        texts.values.filter { it.isQuran }.forEach { assertTrue(it.id, it.track != null || it.place != null) }
        assertEquals(28, texts.getValue("q_sadri").lastVerse)
        assertEquals(25, texts.getValue("q_sadri").place!!.verse)
        assertNull(texts.getValue("istighfar").place)
    }

    @Test fun memoIsKept() = runBlocking {
        app.memos.saveText(TextMemoRow("istighfar", 2, 0, null))
        assertEquals(2, app.memos.texts().first().single().toMemo().verses)
        app.memos.forgetText("istighfar")
        assertTrue(app.memos.texts().first().isEmpty())
    }
}
