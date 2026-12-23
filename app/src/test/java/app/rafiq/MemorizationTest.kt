package app.rafiq

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.MemoRow
import app.rafiq.data.Quran
import app.rafiq.data.RafiqDatabase
import app.rafiq.domain.Memo
import app.rafiq.domain.Recall
import app.rafiq.domain.memorizable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class MemorizationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val quran = runBlocking { Quran.load(context) }
    private val today = LocalDate.of(2026, 12, 23)

    @Test fun `every bundled recitation is cut into its verses`() {
        val bundled = context.assets.list("coran")!!.filter { it.endsWith(".ogg") }.map { it.substringBefore('.').toInt() }
        assertEquals(bundled.toSet(), (1..114).filter { quran.clips(it) != null }.toSet())
        for (id in bundled) {
            val clips = quran.clips(id)!!
            val surah = quran.surah(id)
            assertEquals(surah.name, surah.verseCount, clips.size)
            assertTrue(surah.name, clips.first().first > 5000 && clips.last().last <= (surah.seconds + 1) * 1000)
            assertTrue(clips.all { it.last - it.first > 1500 })
            // Un recouvrement plus long ferait entendre le verset voisin.
            clips.zipWithNext { a, b -> assertTrue(surah.name, b.first > a.first && b.first - a.last in -50L..2500L) }
        }
    }

    @Test fun `a surah is learned verse by verse then reviewed`() {
        var memo = Memo(112)
        for (n in 1..3) memo = memo.learned(n, 4, today).also { assertNull(it.review) }
        assertEquals(3, memo.learned(1, 4, today).verses)
        memo = memo.learned(4, 4, today)
        assertTrue(memo.isDue(today))
        var day = today
        for (gap in listOf(1L, 3, 7, 14, 30, 30)) {
            memo = memo.recited(Recall.GOOD, day)
            assertEquals(day.plusDays(gap), memo.review)
            assertFalse(memo.isDue(day))
            day = memo.review!!
        }
        // Revoir un verset ne remet pas la sourate au début.
        assertEquals(memo, memo.learned(2, 4, day))
    }

    @Test fun `difficulty brings the next review closer`() {
        val memo = Memo(112, 4, 3, today)
        assertEquals(today.plusDays(7), memo.recited(Recall.HESITANT, today).review)
        assertEquals(Memo(112, 4, 1, today.plusDays(1)), memo.recited(Recall.AGAIN, today))
        assertEquals(today.plusDays(1), Memo(112, 4, 0, today).recited(Recall.HESITANT, today).review)
        // Réciter en avance ne saute pas d'étape, mais une difficulté compte tout de suite.
        assertEquals(memo, memo.recited(Recall.GOOD, today.minusDays(2)))
        assertEquals(today, memo.recited(Recall.AGAIN, today.minusDays(1)).review)
    }

    @Test fun `proposed surahs`() {
        assertEquals(38, memorizable.distinct().size)
        assertEquals(listOf(1, 114, 113), memorizable.take(3))
    }

    @Test fun `progress is kept`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, RafiqDatabase::class.java).allowMainThreadQueries().build()
        val memos = db.memos()
        memos.save(MemoRow(112, 2, 0, null))
        memos.save(MemoRow(112, 4, 1, 20000))
        memos.save(MemoRow(1, 1, 0, null))
        db.weeks().forgetMemo(1)
        assertEquals(listOf(MemoRow(112, 4, 1, 20000)), memos.all().first())
        db.close()
    }
}
