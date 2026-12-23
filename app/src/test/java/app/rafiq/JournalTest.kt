package app.rafiq

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.PrayerLog
import app.rafiq.data.PrayerStatus
import app.rafiq.data.RafiqDatabase
import app.rafiq.domain.Prayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JournalTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), RafiqDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val journal = db.journal()

    @After fun close() = db.close()

    private suspend fun remaining() =
        (journal.backlog().first().firstOrNull { it.prayer == Prayer.FAJR }?.count ?: 0) +
            (journal.missedCounts().first().firstOrNull { it.prayer == Prayer.FAJR }?.count ?: 0)

    @Test fun `old backlog is settled first, then the oldest missed prayer`() = runBlocking {
        journal.setLog(PrayerLog(10, Prayer.FAJR, PrayerStatus.MISSED))
        journal.setLog(PrayerLog(12, Prayer.FAJR, PrayerStatus.MISSED))
        journal.setRemaining(Prayer.FAJR, 3)
        assertEquals(3, remaining())
        journal.makeUpOne(Prayer.FAJR)
        assertEquals(2, remaining())
        journal.makeUpOne(Prayer.FAJR)
        val logs = journal.logsSince(0).first().associate { it.epochDay to it.status }
        assertEquals(mapOf(10L to PrayerStatus.MADE_UP, 12L to PrayerStatus.MISSED), logs)
        repeat(3) { journal.makeUpOne(Prayer.FAJR) }
        assertEquals(0, remaining())
    }

    @Test fun `clearing a log removes only that prayer`() = runBlocking {
        journal.setLog(PrayerLog(10, Prayer.FAJR, PrayerStatus.ON_TIME))
        journal.setLog(PrayerLog(10, Prayer.ASR, PrayerStatus.LATE))
        journal.clearLog(10, Prayer.FAJR)
        assertEquals(listOf(PrayerLog(10, Prayer.ASR, PrayerStatus.LATE)), journal.logsSince(0).first())
    }
}
