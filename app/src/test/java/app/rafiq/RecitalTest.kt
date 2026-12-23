package app.rafiq

import app.rafiq.audio.Recital
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecitalTest {
    private val ikhlas = Recital(
        listOf("قُلْ هُوَ ٱللَّهُ أَحَدٌ", "ٱللَّهُ ٱلصَّمَدُ", "لَمْ يَلِدْ وَلَمْ يُولَدْ", "وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ"), fatiha = false,
    )

    private fun Recital.hearAll(vararg parts: String) = parts.fold(nothing) { marks, part -> hear(marks, listOf(part)) }

    @Test fun `follows a recitation heard in pieces`() {
        val marks = ikhlas.hearAll("بسم الله الرحمن الرحيم", "قل هو الله أحد الله", "الصمد لم يلد", "ولم يولد ولم يكن له كفوا أحد")
        assertEquals("1".repeat(15), marks)
        assertTrue(ikhlas.complete(marks))
    }

    @Test fun `the opening words are not taken for the verse`() =
        assertEquals(ikhlas.nothing, ikhlas.hearAll("أعوذ بالله من الشيطان الرجيم بسم الله الرحمن الرحيم"))

    @Test fun `a wrong word is marked and can be corrected`() {
        val wrong = ikhlas.hearAll("قل هو الله أحد الله الصمد لم يلد ولم يوجد ولم")
        assertEquals("1111" + "11" + "1110" + "1????", wrong)
        // Dans le verset commencé, on peut se reprendre.
        val hesitant = ikhlas.hearAll("قال هو الله")
        assertEquals("011?", hesitant.take(4))
        assertEquals("1111", ikhlas.hear(hesitant, listOf("قل هو الله أحد")).take(4))
    }

    @Test fun `a skipped verse is marked`() {
        val marks = ikhlas.hearAll("قل هو الله أحد", "لم يلد ولم يولد")
        assertEquals("1111" + "00" + "1111" + "?????", marks)
        assertEquals(3, ikhlas.versesDone(marks))
    }

    @Test fun `unrelated speech changes nothing`() = assertEquals(ikhlas.nothing, ikhlas.hearAll("السلام عليكم", "كيف حالك"))
}
