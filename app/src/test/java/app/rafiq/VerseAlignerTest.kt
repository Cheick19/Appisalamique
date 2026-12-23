package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.audio.LevelMeter
import app.rafiq.audio.Timings
import app.rafiq.audio.VerseAligner
import app.rafiq.data.Quran
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Compare le calcul du téléphone aux repères contrôlés des sept sourates fournies. */
@RunWith(RobolectricTestRunner::class)
class VerseAlignerTest {
    private val quran = runBlocking { Quran.load(ApplicationProvider.getApplicationContext<Context>()) }
    private val basmala = quran.verses(1).list.first()
    private val levels = javaClass.getResource("/volumes.txt")!!.readText().trim().lines().associate { line ->
        val parts = line.split(' ')
        parts[0].toInt() to parts.drop(1).map { it.toFloat() }.toFloatArray()
    }

    @Test fun `finds every verse of the known recitations`() {
        assertEquals(7, levels.size)
        for ((id, level) in levels) {
            val found = VerseAligner.align(level, quran.verses(id).list, basmala)!!
            quran.clips(id)!!.zip(found).forEachIndexed { i, (known, near) ->
                assertTrue("$id:${i + 1} $known $near", abs(known.first - near.first) < 350)
            }
        }
    }

    @Test fun `stays on track in a long recitation with pauses inside verses`() {
        val random = Random(4)
        var wrong = 0
        var total = 0
        repeat(30) {
            var all = FloatArray(0)
            val pieces = mutableListOf<Pair<Long, String>>()
            levels.keys.shuffled(random).forEachIndexed { n, id ->
                val clips = quran.clips(id)!!
                val cut = if (n == 0) 0 else (clips[0].first / VerseAligner.WINDOW).toInt()
                val offset = (all.size - cut) * VerseAligner.WINDOW
                clips.forEachIndexed { i, c -> pieces += c.first + offset to quran.verses(id).list[i] }
                all += levels.getValue(id).drop(cut)
            }
            // Des versets voisins réunis font de longs versets, avec de vraies pauses au milieu.
            val long = mutableListOf<Pair<Long, String>>()
            while (pieces.isNotEmpty()) {
                val group = List(minOf(random.nextInt(1, 4), pieces.size)) { pieces.removeAt(0) }
                long += group.first().first to group.joinToString(" ") { it.second }
            }
            val found = VerseAligner.align(all, long.map { it.second }, basmala)!!
            total += long.size
            wrong += long.zip(found).count { (known, near) -> abs(known.first - near.first) > 600 }
        }
        assertTrue("$wrong sur $total", wrong < total * .08)
    }

    @Test fun `refuses a recording that does not fit`() {
        assertEquals(null, VerseAligner.align(levels.getValue(108), quran.verses(2).list, basmala))
        assertEquals(null, VerseAligner.align(FloatArray(0), quran.verses(108).list, basmala))
    }

    @Test fun `verse at a given time`() {
        val timings = Timings(quran.clips(112)!!, true)
        assertEquals(listOf(0, 1, 1, 2, 4), listOf(0L, 7750, 11600, 12000, 25000).map(timings::verseAt))
    }

    @Test fun `meter does not drift`() {
        val meter = LevelMeter().apply { format(44_100, 2) }
        // Dix minutes en stéréo, par blocs irréguliers ; le second canal ne compte pas.
        val block = ShortArray(2 * 1_470) { if (it % 2 == 0) (sin(it / 9.0) * 16_384).toInt().toShort() else 0 }
        repeat(18_000) { meter.add(block) }
        val levels = meter.levels()
        assertEquals(24_000, levels.size)
        assertTrue(levels.all { abs(it + 9) < .5 })
    }
}
