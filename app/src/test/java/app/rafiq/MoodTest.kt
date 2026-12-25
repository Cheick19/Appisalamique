package app.rafiq

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.MoodSky
import app.rafiq.data.Moods
import app.rafiq.data.Quran
import app.rafiq.data.asset
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MoodTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val moods = Moods.load(app)

    @Test fun `each mood has its own sky and everything cites a source`() {
        assertEquals(MoodSky.entries.toSet(), moods.list.map { it.sky }.toSet())
        assertEquals(moods.list.size, moods.list.map { it.id }.toSet().size)
        val reference = Regex("(Bukhari|Muslim|Tirmidhi|Abou Daoud|Ibn Majah) \\d+( ; .+)?")
        moods.list.forEach {
            assertTrue(it.id, reference.matches(it.hadithSource) && reference.matches(it.act.source))
            assertTrue(it.id, it.recitation.source.isNotEmpty())
        }
        val drawings = JSONObject(app.asset("dessins.json"))
        moods.list.forEach { assertTrue(it.act.image, drawings.has(it.act.image)) }
    }

    @Test fun `verses exist and heavy moods point to human help`() = runBlocking {
        val quran = Quran.load(app)
        moods.list.forEach { assertTrue(it.id, it.verse.verses.last <= quran.surah(it.verse.surah).verseCount) }
        assertEquals(setOf("tristesse", "inquietude", "solitude", "decouragement", "deuil"), moods.list.filter { it.care }.map { it.id }.toSet())
    }
}
