package app.rafiq

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.MetadataRetriever
import androidx.test.core.app.ApplicationProvider
import app.rafiq.audio.AudioState
import app.rafiq.audio.QuranFiles
import app.rafiq.data.Quran
import app.rafiq.data.asset
import app.rafiq.data.recitations
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDownloadManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuranTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val quran = runBlocking { Quran.load(context) }

    @Test fun `text is complete`() {
        assertEquals((1..114).toList(), quran.surahs.map { it.id })
        assertEquals(6236, quran.surahs.sumOf { it.verseCount })
        for (s in quran.surahs) {
            val verses = quran.verses(s.id)
            assertEquals(s.name, s.verseCount, verses.list.size)
            assertTrue(s.name, verses.list.none { it.isBlank() })
        }
    }

    @Test fun `basmala is set apart without losing a character`() {
        val raw = context.asset("coran/texte.txt").lines().map { it.split('|') }.filter { it.size == 3 }
            .associate { (it[0].toInt() to it[1].toInt()) to it[2] }
        for (id in 1..114) {
            val verses = quran.verses(id)
            assertEquals(id == 1 || id == 9, verses.basmala == null)
            assertEquals(raw[id to 1], listOfNotNull(verses.basmala, verses.list.first()).joinToString(" "))
            verses.basmala?.let { assertEquals(raw[1 to 1]!!.substringAfter(" "), it.substringAfter(" ")) }
        }
    }

    @Test fun `every verse has its meaning and every note its call`() {
        val call = Regex("""\[\d+]""")
        for (s in quran.surahs) {
            val meanings = quran.meanings(s.id)
            assertEquals(s.name, s.verseCount, meanings.size)
            for (m in meanings) {
                assertTrue(s.name, m.text.isNotBlank())
                assertEquals(m.text, call.findAll(m.text).count(), call.findAll(m.notes.orEmpty()).count())
            }
        }
        assertEquals("Par le Temps !", quran.meanings(103).first().text)
    }

    @Test fun `passages quote the same translation as the quran tab`() {
        val texts = context.recitations()
        assertEquals(quran.meanings(1).drop(1).joinToString("\n") { it.text }, texts.getValue("fatiha").meaning)
        assertEquals(quran.meanings(2)[254].text, texts.getValue("kursi").meaning)
        for (id in listOf(103, 108, 109, 112, 113, 114)) {
            assertTrue("$id", texts.values.any { it.meaning == quran.meanings(id).joinToString("\n") { m -> m.text } })
        }
    }

    @Test fun `tanzil notice stays with the text`() =
        assertTrue("CHANGING IT IS NOT ALLOWED" in context.asset("coran/texte.txt"))

    @Test fun `bundled recitations can be read`() {
        val files = context.assets.list("coran")!!.filter { it.endsWith(".ogg") }
        assertTrue("001.ogg" in files)
        for (file in files) {
            val item = MediaItem.fromUri(QuranFiles.bundled(file))
            val us = MetadataRetriever.Builder(context, item).build().use { it.retrieveDurationUs().get(20, TimeUnit.SECONDS) }
            val expected = file.substringBefore('.').toIntOrNull()?.let { quran.surah(it).seconds } ?: continue
            assertEquals(file, expected.toDouble(), us / 1e6, 2.0)
        }
    }

    @Test fun `long surah is downloaded then removed`() {
        val files = QuranFiles(context)
        val surah = quran.surah(36)
        val track = surah.track
        val manager = context.getSystemService(DownloadManager::class.java)
        assertEquals(AudioState.Missing(false), files.state(track))

        assertTrue(files.download(track, surah.name))
        assertTrue(files.state(track) is AudioState.Loading)
        val request = shadowOf(manager).getRequest(
            context.getSharedPreferences("downloads", Context.MODE_PRIVATE).getLong("036", -1),
        )
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/" + surah.audio,
            Uri.decode(shadowOf(request).uri.toString()),
        )

        (shadowOf(request) as ShadowDownloadManager.ShadowRequest).setStatus(DownloadManager.STATUS_FAILED)
        assertEquals(AudioState.Missing(true), files.state(track))

        files.download(track, surah.name)
        files.remove(track)
        assertEquals(AudioState.Missing(false), files.state(track))
    }

    @Test fun `every audio path is a plain file name`() {
        val missing = quran.surahs.filter { it.audio == null }.map { it.id }
        assertEquals(listOf(28, 89), missing)
        for (s in quran.surahs - missing.map(quran::surah).toSet()) {
            assertTrue(s.audio, '%' !in s.audio!! && "Chapter_${s.id}," in s.audio!!)
            assertTrue(s.name, s.seconds > 0 && s.megabytes > 0)
        }
    }

    @Test fun `every quran passage can be listened to`() {
        val ids = context.recitations().values.filter { it.track?.path != null }.map { it.id }.toSet()
        assertEquals(setOf("fatiha", "ikhlas", "kawthar", "asr", "falaq", "nas", "kafirun", "kursi", "baqara_fin"), ids)
    }

    @Test fun `states without download`() {
        val files = QuranFiles(context)
        assertEquals(AudioState.Unavailable, files.state(quran.surah(28).track))
        assertTrue((files.state(quran.surah(1).track) as AudioState.Ready).bundled)
    }
}
