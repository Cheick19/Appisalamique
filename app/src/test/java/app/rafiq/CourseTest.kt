package app.rafiq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.rafiq.data.Course
import app.rafiq.data.Quran
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CourseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val course = runBlocking { Course.load(context) }
    private val quran = runBlocking { Quran.load(context) }

    @Test fun `every page cites its source and is illustrated`() {
        for (l in course.lessons) for (p in l.pages) {
            assertTrue("${l.id} / ${p.title}", p.source != null || p.verse != null || p.recitations.isNotEmpty())
            assertTrue("${l.id} / ${p.title}", p.images.isNotEmpty())
        }
    }

    @Test fun `quoted and cited verses exist`() {
        val cited = Regex("""(\d{1,3}):(\d{1,3})(?:-(\d{1,3}))?""")
        for (l in course.lessons) {
            for (v in l.pages.mapNotNull { it.verse }) assertTrue(l.id, v.verses.last <= quran.surah(v.surah).verseCount && !v.verses.isEmpty())
            for (text in l.pages.mapNotNull { it.source } + l.quiz.map { it.why }) for (m in cited.findAll(text)) {
                val (surah, from, to) = m.destructured
                assertTrue("${l.id} : ${m.value}", surah.toInt() in 1..114 && (to.ifEmpty { from }).toInt() <= quran.surah(surah.toInt()).verseCount)
            }
        }
    }

    @Test fun `every question has one listed answer`() {
        assertEquals(course.lessons.size, course.lessons.map { it.id }.toSet().size)
        for (l in course.lessons) {
            assertTrue(l.id, l.quiz.size >= 2)
            for (q in l.quiz) {
                assertTrue(q.text, q.answer in q.options.indices && q.options.size >= 2)
                assertEquals(q.text, q.options.size, q.options.toSet().size)
                assertTrue(q.text, q.why.isNotBlank())
            }
        }
        // La bonne réponse ne doit pas être toujours à la même place.
        val first = course.lessons.flatMap { it.quiz }.count { it.answer == 0 }
        assertTrue("$first", first in 35..100)
    }

    @Test fun `the course goes on from lesson to lesson`() {
        assertEquals("but", course.next(emptySet())?.id)
        assertEquals("islam", course.next(setOf("but"))?.id)
        assertNull(course.next(course.lessons.map { it.id }.toSet()))
        assertNull(course.after(course.lessons.last()))
    }
}
