package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Practices
import app.rafiq.domain.Act
import app.rafiq.domain.DailyProgram
import app.rafiq.domain.Hijri
import app.rafiq.domain.Memo
import app.rafiq.domain.Profile
import app.rafiq.domain.Reminders
import app.rafiq.domain.memorizable
import app.rafiq.domain.nextToMemorize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class DayPathTest {
    private val today = LocalDate.of(2026, 12, 23)

    @Test fun `review first, then finish, then start`() {
        val learning = Memo(114, 2)
        val later = Memo(1, 7, 1, today.plusDays(2))
        assertEquals(1, nextToMemorize(emptyList(), today).surah)
        assertEquals(learning, nextToMemorize(listOf(learning, later), today))
        assertEquals(1, nextToMemorize(listOf(learning, later.copy(review = today)), today).surah)
        assertEquals(Memo(114), nextToMemorize(listOf(later), today))
        // Tout est su : la révision la plus proche.
        val all = memorizable.mapIndexed { i, id -> Memo(id, 3, 5, today.plusDays(40L - i)) }
        assertEquals(memorizable.last(), nextToMemorize(all, today).surah)
    }

    @Test fun `a different sourced practice every day`() {
        val practices = Practices.load(ApplicationProvider.getApplicationContext<Context>())
        val month = (0L until practices.list.size).map { practices.of(today.plusDays(it)).id }
        assertEquals(practices.list.size, month.toSet().size)
        assertTrue(practices.list.all { it.source.isNotBlank() })
    }

    @Test fun `path steps stay out of the worship programme`() {
        for (profile in Profile.entries) for (d in 0L..400L) {
            val date = today.plusDays(d)
            assertTrue(DailyProgram.of(date, Hijri.of(date), profile).none { it in Reminders.path })
        }
    }
}
