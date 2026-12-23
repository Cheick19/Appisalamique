package app.rafiq

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.FastLog
import app.rafiq.data.FastStatus
import app.rafiq.data.Quran
import app.rafiq.data.RafiqDatabase
import app.rafiq.domain.Act
import app.rafiq.domain.DailyProgram
import app.rafiq.domain.FastTimes
import app.rafiq.domain.Hijri
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Profile
import app.rafiq.domain.Ramadan
import app.rafiq.domain.Reminders
import app.rafiq.domain.Settings
import app.rafiq.domain.Zakat
import app.rafiq.ui.parseAmount
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class RamadanTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = Settings(onboarded = true)
    private val zone = settings.place.zone
    private val month1447 = Ramadan.currentOrNext(LocalDate.of(2026, 1, 1), 0)
    private fun LocalDate.at(hour: Int): Instant = atTime(hour, 0).atZone(zone).toInstant()

    @Test fun `finds the month before, during and after`() {
        assertEquals(LocalDate.of(2026, 2, 18), month1447.start)
        assertEquals(LocalDate.of(2026, 3, 19), month1447.days.last())
        for (d in month1447.days) {
            assertEquals(month1447, Ramadan.currentOrNext(d, 0))
            assertEquals(month1447, Ramadan.currentOrLast(d, 0))
        }
        assertEquals(1448, Ramadan.currentOrNext(LocalDate.of(2026, 3, 20), 0).year)
        assertEquals(1447, Ramadan.currentOrLast(LocalDate.of(2026, 12, 23), 0).year)
        assertEquals(month1447.start.minusDays(1), Ramadan.currentOrNext(LocalDate.of(2026, 1, 1), 1).start)
        assertEquals(12, month1447.dayNumber(month1447.days[11]))
    }

    @Test fun `fast times move to the next day after iftar and stop with the month`() {
        val first = month1447.start
        assertNull(FastTimes.next(first.minusDays(1).at(12), settings))
        // Le soir qui précède le premier jour, on prépare déjà le souhour.
        assertEquals(first, FastTimes.next(first.minusDays(1).at(22), settings)?.date)
        assertEquals(first, FastTimes.next(first.at(12), settings)?.date)
        assertEquals(first.plusDays(1), FastTimes.next(first.at(22), settings)?.date)
        assertNull(FastTimes.next(month1447.days.last().at(22), settings))
        val prayers = PrayerCalculator.day(first, settings)!!.prayers
        assertEquals(prayers[Prayer.FAJR], FastTimes.of(first, settings)!!.suhurEnd)
        assertEquals(prayers[Prayer.MAGHRIB], FastTimes.of(first, settings)!!.iftar)
    }

    @Test fun `suhur alarm only rings in Ramadan`() {
        fun next(now: Instant) = Reminders.next(Act.FAST_RAMADAN, now, settings)
        fun suhur(d: LocalDate) = FastTimes.of(d, settings)!!.suhurEnd.minusSeconds(45 * 60)
        assertEquals(suhur(month1447.start), next(LocalDate.of(2026, 1, 1).at(12)))
        assertEquals(suhur(month1447.days[1]), next(month1447.start.at(12)))
        val nextYear = Ramadan.currentOrNext(LocalDate.of(2026, 4, 1), 0).start
        assertEquals(suhur(nextYear), next(month1447.days.last().at(12)))
        assertNull(Reminders.next(Act.FAST_RAMADAN, LocalDate.of(2026, 1, 1).at(12), settings.copy(reminders = mapOf(Act.FAST_RAMADAN to null))))
    }

    @Test fun `last ten nights and zakat al-fitr`() {
        fun program(d: LocalDate) = DailyProgram.of(d, Hijri.of(d), Profile.NEW_MUSLIM)
        assertFalse(Act.LAYLAT_QADR in program(month1447.days[18]))
        assertTrue(Act.LAYLAT_QADR in program(month1447.days[19]))
        val eid = program(month1447.days.last().plusDays(1))
        assertTrue(Act.ZAKAT_FITR in eid && Act.LAYLAT_QADR !in eid)
        assertTrue(eid.indexOf(Act.ZAKAT_FITR) < eid.indexOf(Act.EID_PRAYER))
    }

    @Test fun `zakat follows the gold threshold`() {
        assertNull(Zakat.of(null, 5000.0, 0.0, 0.0, 0.0))
        assertEquals(212.5, Zakat.of(100.0, 8500.0, 0.0, 0.0, 0.0)!!.amount, 1e-9)
        assertFalse(Zakat.of(100.0, 8499.0, 0.0, 0.0, 0.0)!!.isDue)
        assertEquals(250.0, Zakat.of(100.0, 9000.0, 1000.0, 2000.0, 2000.0)!!.amount, 1e-9)
        assertEquals(0.0, Zakat.of(100.0, 1000.0, 0.0, 0.0, 5000.0)!!.base, 0.0)
        assertEquals(1250.5, parseAmount("1 250,50")!!, 0.0)
        assertNull(parseAmount("1.250,50"))
    }

    @Test fun `reading plan covers the whole Quran once`() {
        val quran = runBlocking { Quran.load(context) }
        val all = quran.surahs.flatMap { s -> (1..s.verseCount).map { s.id to it } }
        for (parts in listOf(30, 60, 120, 240)) {
            var next = 0
            for (i in 0 until parts) {
                val (from, to) = quran.portion(i, parts)
                assertEquals("$i/$parts", all[next], from.surah to from.verse)
                next = all.indexOf(to.surah to to.verse) + 1
            }
            assertEquals(all.size, next)
        }
    }

    @Test fun `made up days settle the old backlog first`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, RafiqDatabase::class.java).allowMainThreadQueries().build()
        val fasts = db.fasts()
        fasts.setLog(FastLog(5, FastStatus.TO_MAKE_UP))
        fasts.setLog(FastLog(6, FastStatus.FASTED))
        fasts.setRemaining(2)
        assertEquals(1, fasts.backlog().first())
        repeat(3) { fasts.makeUpOne() }
        assertEquals(0, fasts.backlog().first())
        assertEquals(listOf(FastLog(5, FastStatus.MADE_UP), FastLog(6, FastStatus.FASTED)), fasts.logs().first())
        db.close()
    }

    @Test fun `updating the app keeps the journal`() = runBlocking {
        for (version in 1..2) {
            val name = "ancienne$version.db"
            val schema = JSONObject(File("schemas/app.rafiq.data.RafiqDatabase/$version.json").readText()).getJSONObject("database")
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
                val tables = schema.getJSONArray("entities")
                for (i in 0 until tables.length()) tables.getJSONObject(i).let {
                    old.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", it.getString("tableName")))
                }
                old.execSQL("INSERT INTO PrayerLog VALUES (10, 'FAJR', 'MISSED')")
                if (version == 2) old.execSQL("INSERT INTO FastLog VALUES (5, 'FASTED')")
                old.version = version
            }
            val db = Room.databaseBuilder(context, RafiqDatabase::class.java, name).allowMainThreadQueries().build()
            assertEquals(1, db.journal().missedCounts().first().single().count)
            assertEquals(version - 1, db.fasts().logs().first().size)
            assertEquals(0, db.memos().all().first().size)
            db.close()
        }
    }
}
