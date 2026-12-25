package app.rafiq

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Part
import app.rafiq.data.UsageReport
import app.rafiq.data.UsageStore
import app.rafiq.data.UsageWeek
import app.rafiq.data.report
import app.rafiq.data.usageStore
import app.rafiq.domain.Settings
import app.rafiq.ui.asksOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class UsageTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val store = UsageStore(app)
    private val friday = LocalDate.of(2026, 12, 18)

    private fun usage() = runBlocking { store.usage.first() }

    @Before fun clear() { runBlocking { app.usageStore.edit { it.clear() } } }

    @Test fun `nothing is written before consent or after refusal`() = runBlocking {
        store.note(friday, Part.QURAN)
        assertNull(usage().consent)
        assertNull(usage().current)
        store.setConsent(true)
        store.note(friday, Part.QURAN)
        assertEquals(setOf(Part.QURAN), usage().current?.parts)
        store.setConsent(false)
        store.note(friday, Part.QURAN)
        assertEquals(setOf("consent"), app.usageStore.data.first().asMap().keys.map { it.name }.toSet())
    }

    @Test fun `weeks close on friday and only the last one is kept`() = runBlocking {
        store.setConsent(true)
        store.note(friday, null)
        store.note(friday, Part.QURAN)
        store.note(friday.plusDays(6), Part.TASBIH)
        assertNull(usage().last)
        store.note(friday.plusDays(7), null)
        val u = usage()
        assertEquals(UsageWeek(friday.toEpochDay(), setOf(friday.toEpochDay(), friday.toEpochDay() + 6), setOf(Part.QURAN, Part.TASBIH)), u.last)
        assertEquals(1, u.current?.days?.size)
        store.note(friday.plusDays(28), null)
        assertEquals(friday.plusDays(7).toEpochDay(), usage().last?.start)

        val settings = Settings()
        assertEquals(1..1, usage().report(u.last!!, settings, 0, "1").seniority)
        val now = usage().report(usage().current!!, settings, 7, "1")
        assertEquals(5..12, now.seniority)
        assertEquals(6..20, now.lessons)
    }

    /** Ajouter un champ au résumé change ce que la personne a accepté : revoir l'écran d'accord avant de modifier cette liste. */
    @Test fun `the report holds only what the consent page lists`() {
        val fields = UsageReport::class.java.declaredFields.filterNot { it.isSynthetic || java.lang.reflect.Modifier.isStatic(it.modifiers) }.map { it.name }
        assertEquals(setOf("version", "week", "days", "parts", "seniority", "lessons", "profile", "country"), fields.toSet())
        assertTrue(Part.entries.none { "MOOD" in it.name })
    }

    @Test fun `the question waits a week, then a month`() = runBlocking {
        assertFalse(usage().asksOn(friday))
        store.planQuestion(friday)
        store.planQuestion(friday.plusDays(3))
        assertFalse(usage().asksOn(friday.plusDays(6)))
        assertTrue(usage().asksOn(friday.plusDays(7)))
        store.nextQuestion(friday.plusDays(7))
        assertEquals(1, usage().question)
        assertFalse(usage().asksOn(friday.plusDays(36)))
        assertTrue(usage().asksOn(friday.plusDays(37)))
    }
}
