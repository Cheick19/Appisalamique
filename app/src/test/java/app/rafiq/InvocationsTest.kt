package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Invocations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InvocationsTest {
    private val sets = Invocations.load(ApplicationProvider.getApplicationContext<Context>()).sets.associateBy { it.id }

    @Test fun `morning and evening use their own wording`() {
        val morning = sets.getValue("morning").items.map { it.text.id }
        val evening = sets.getValue("evening").items.map { it.text.id }
        assertTrue(morning.none { it.endsWith("_soir") } && evening.none { it.endsWith("_matin") })
        assertTrue("reveil" in morning && "kalimat" in evening)
    }

    @Test fun `repetitions follow the hadiths`() {
        fun repeat(set: String, text: String) = sets.getValue(set).items.first { it.text.id == text }.repeat
        assertEquals(listOf(33, 33, 34), listOf("subhan", "hamd", "akbar").map { repeat("sleep", it) })
        assertEquals(100, repeat("morning", "tasbih"))
        assertEquals(3, repeat("evening", "ikhlas"))
    }

    @Test fun `every set has a short version`() =
        sets.values.forEach { set -> assertTrue(set.id, set.items.count { it.essential } in 3 until set.items.size) }
}
