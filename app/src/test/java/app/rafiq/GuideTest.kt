package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Course
import app.rafiq.data.Guide
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GuideTest {
    private val guide = Guide.load(ApplicationProvider.getApplicationContext<Context>())
    private val course = runBlocking { Course.load(ApplicationProvider.getApplicationContext<Context>()) }

    @Test fun `every teaching cites its source`() {
        for (lesson in guide.lessons) for (step in lesson.steps) {
            assertTrue("${lesson.id} / ${step.title}", step.source != null || step.recitations.isNotEmpty())
        }
    }

    @Test fun `every step is illustrated`() {
        val drawings = JSONObject(ApplicationProvider.getApplicationContext<Context>().assets.open("dessins.json").reader().readText())
        val used = mutableSetOf<String>()
        for (lesson in guide.lessons) {
            used += lesson.image
            for (step in lesson.steps) {
                val images = step.images.ifEmpty { step.recitations.mapNotNull { it.image } }
                assertTrue("${lesson.id} / ${step.title}", images.isNotEmpty() || lesson.id == "texts")
                used += images
            }
        }
        for (module in course.modules) {
            used += module.image
            for (lesson in module.lessons) used += lesson.pages.flatMap { it.images } + lesson.image
        }
        assertEquals(drawings.keys().asSequence().toSet(), used)
    }

    @Test fun `obligations of wudu are all taught`() {
        val wudu = guide.lessons.first { it.id == "wudu" }
        val obligatory = wudu.steps.filter { it.rank?.name == "OBLIGATORY" }.map { it.title }
        // Les deux autres obligations, frotter et enchaîner, sont dans la note finale.
        assertEquals(
            listOf("L'intention", "Laver le visage", "Laver les bras", "Essuyer la tête", "Laver les pieds"), obligatory,
        )
        assertTrue("frotter" in wudu.note!! && "enchaîner" in wudu.note!!)
    }

    @Test fun `arabic texts contain only arabic`() {
        val texts = guide.lessons.flatMap { it.steps }.flatMap { it.recitations }.distinct()
        assertEquals(17, texts.size)
        texts.forEach { r -> assertTrue(r.id, r.arabic.none { it in 'a'..'z' || it in 'A'..'Z' }) }
    }
}
