package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Dhikr
import app.rafiq.data.DhikrStep
import app.rafiq.data.SeriesPlace
import app.rafiq.data.Tasbih
import app.rafiq.data.TasbihStore
import app.rafiq.data.beads
import app.rafiq.data.inRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class TasbihTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun `every dhikr has a merit and a source`() {
        val all = Tasbih.load(context).groups.flatMap { it.items }
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { !it.merit.isNullOrBlank() && !it.source.isNullOrBlank() })
        // Après la prière : 33 + 33 + 33 + 1 = 100, après les trois demandes de pardon et « Tu es la Paix ».
        assertEquals(listOf(3, 1, 33, 33, 33, 1), all.first { it.id == "apres_priere" }.steps.map { it.count })
        assertEquals(100, all.first { it.id == "coucher" }.steps.sumOf { it.count })
    }

    @Test fun `a series moves on by itself and can go back`() {
        val sizes = listOf(3, 1, 2)
        var place = SeriesPlace()
        repeat(3) { place = place.add(sizes) }
        assertEquals(SeriesPlace(1, 0), place)
        assertEquals(SeriesPlace(0, 2), place.minus(sizes))
        repeat(9) { place = place.add(sizes) }
        assertEquals(SeriesPlace(3, 0), place)
        repeat(9) { place = place.minus(sizes) }
        assertEquals(SeriesPlace(), place)
    }

    @Test fun `rounds restart at one`() {
        assertEquals(listOf(0, 1, 33, 1, 33), listOf(0, 1, 33, 34, 66).map { inRound(it, 33) })
        assertEquals(250, inRound(250, 0))
    }

    @Test fun `beads share a big number evenly`() {
        assertEquals(listOf(1, 3, 33, 34, 25, 33), listOf(1, 3, 33, 34, 100, 0).map { beads(it) })
    }

    @Test fun `my wird is kept with its place`() {
        val today = LocalDate.of(2026, 12, 23)
        val texts = Tasbih.load(context).texts
        val store = TasbihStore(context)
        store.setWird(listOf(DhikrStep(texts.getValue("la_ilaha"), 100), DhikrStep(null, 50, "Mon zikr")))
        store.setPlace(Dhikr.WIRD, today, SeriesPlace(1, 20))
        assertEquals(listOf("Lâ ilâha illa llâh" to 100, "Mon zikr" to 50), TasbihStore(context).wird(texts).map { it.title to it.count })
        assertEquals(SeriesPlace(1, 20), TasbihStore(context).place(Dhikr.WIRD, today))
        assertEquals(SeriesPlace(), TasbihStore(context).place(Dhikr.WIRD, today.plusDays(1)))
        store.setWird(store.wird(texts).take(1))
        assertEquals(SeriesPlace(), store.place(Dhikr.WIRD, today))
    }

    @Test fun `the count is kept for the day only`() {
        val today = LocalDate.of(2026, 12, 23)
        TasbihStore(context).setCount("hawla", today, 40)
        assertEquals(40, TasbihStore(context).count("hawla", today))
        assertEquals(0, TasbihStore(context).count("hawla", today.plusDays(1)))
    }
}
