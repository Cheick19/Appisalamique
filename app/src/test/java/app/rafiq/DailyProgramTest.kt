package app.rafiq

import app.rafiq.domain.Act
import app.rafiq.domain.DailyProgram
import app.rafiq.domain.Hijri
import app.rafiq.domain.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyProgramTest {
    private val fasts = Act.entries.filter { it.name.startsWith("FAST_") }.toSet()
    private fun program(d: LocalDate, p: Profile = Profile.REGULAR) = DailyProgram.of(d, Hijri.of(d), p)

    @Test fun `known hijri dates`() {
        assertEquals(Hijri(1, 9, 1447), Hijri.of(LocalDate.of(2026, 2, 18)))
        assertEquals(Hijri(1, 10, 1447), Hijri.of(LocalDate.of(2026, 3, 20)))
        assertEquals(Hijri(2, 9, 1447), Hijri.of(LocalDate.of(2026, 2, 18), 1))
    }

    @Test fun `never suggests fasting on forbidden days, never more than one fast`() {
        for (i in 0L..3000L) {
            val d = LocalDate.of(2025, 1, 1).plusDays(i)
            val h = Hijri.of(d)
            for (profile in Profile.entries) {
                val today = program(d, profile).filter { it in fasts }
                assertTrue("$d", today.size <= 1)
                if (h.isFastingForbidden) assertEquals("$d", emptyList<Act>(), today)
                assertEquals("$d", h.isRamadan, Act.FAST_RAMADAN in today)
            }
        }
    }

    @Test fun `arafah and eid`() {
        assertTrue(Act.FAST_ARAFAH in program(LocalDate.of(2026, 5, 26)))
        val eid = program(LocalDate.of(2026, 5, 27))
        assertTrue(Act.EID_PRAYER in eid)
    }

    @Test fun `friday acts and short programme for new muslims`() {
        val friday = LocalDate.of(2026, 1, 9)
        assertTrue(Act.FRIDAY_KAHF in program(friday))
        assertFalse(Act.FRIDAY_KAHF in program(friday.plusDays(1)))
        assertEquals(listOf(Act.QURAN, Act.SLEEP), program(friday.plusDays(1), Profile.NEW_MUSLIM))
        assertTrue(Act.FAMILY in program(friday, Profile.PARENT))
    }
}
