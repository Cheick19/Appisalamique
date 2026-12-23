package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Names
import app.rafiq.data.Quran
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class NamesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val names = Names.load(context).list

    @Test fun `there are 99 different names, each with one reference`() {
        assertEquals(99, names.size)
        assertEquals(99, names.map { it.name }.toSet().size)
        assertEquals(99, names.map { it.arabic }.toSet().size)
        val quran = runBlocking { Quran.load(context) }
        for (n in names) {
            assertTrue(n.name, (n.verse == null) != (n.source == null))
            assertTrue(n.name, n.meaning.isNotBlank() && n.live.isNotBlank())
            n.verse?.let { assertTrue(n.name, it.verses.last <= quran.surah(it.surah).verseCount) }
        }
    }

    @Test fun `the name of the day goes through the whole list`() {
        val first = LocalDate.of(2026, 12, 23)
        assertEquals((0..98).toSet(), (0L..98L).map { Names.indexOf(first.plusDays(it), 99) }.toSet())
        assertTrue(Names.indexOf(LocalDate.of(1960, 1, 1), 99) in 0..98)
    }
}
