package app.rafiq.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Versets cités dans une leçon : le texte et le sens viennent toujours de l'onglet Coran. */
data class VerseRef(val surah: Int, val verses: IntRange) {
    companion object {
        /** « 2:255 » ou « 112:1-4 ». */
        fun parse(text: String): VerseRef {
            val (surah, verses) = text.split(':')
            val bounds = verses.split('-').map { it.toInt() }
            return VerseRef(surah.toInt(), bounds.first()..bounds.last())
        }
    }
}

data class CoursePage(
    val title: String,
    val body: String,
    val source: String?,
    val verse: VerseRef?,
    val images: List<String>,
    val recitations: List<Recitation>,
)

data class Question(val text: String, val options: List<String>, val answer: Int, val why: String)

data class CourseLesson(
    val id: String,
    val title: String,
    val summary: String,
    val image: String,
    val pages: List<CoursePage>,
    val quiz: List<Question>,
)

data class CourseModule(val id: String, val title: String, val summary: String, val image: String, val lessons: List<CourseLesson>)

/** Parcours « Apprendre l'islam », relu et corrigé dans assets/parcours.json, sans toucher au code. */
class Course private constructor(val reviewed: Boolean, val sources: List<String>, val modules: List<CourseModule>) {
    val lessons = modules.flatMap { it.lessons }

    /** Première leçon pas encore suivie, null quand tout est fait. */
    fun next(done: Set<String>) = lessons.firstOrNull { it.id !in done }

    fun after(lesson: CourseLesson) = lessons.getOrNull(lessons.indexOf(lesson) + 1)

    companion object {
        @Volatile private var loaded: Course? = null

        suspend fun load(context: Context): Course = loaded ?: withContext(Dispatchers.IO) {
            val recitations = context.recitations()
            val root = JSONObject(context.asset("parcours.json"))
            val modules = root.getJSONArray("modules").objects().map { m ->
                CourseModule(
                    m.getString("id"), m.getString("title"), m.getString("summary"), m.getString("image"),
                    m.getJSONArray("lessons").objects().map { l ->
                        CourseLesson(
                            l.getString("id"), l.getString("title"), l.getString("summary"), l.getString("image"),
                            l.getJSONArray("steps").objects().map { p ->
                                CoursePage(
                                    p.getString("title"), p.getString("body"), p.text("source"),
                                    p.text("verse")?.let(VerseRef::parse), p.getJSONArray("images").strings(),
                                    p.optJSONArray("recite")?.strings().orEmpty().map(recitations::getValue),
                                )
                            },
                            l.getJSONArray("quiz").objects().map { q ->
                                Question(
                                    q.getString("question"), q.getJSONArray("options").strings(), q.getInt("answer"), q.getString("why"),
                                )
                            },
                        )
                    },
                )
            }
            Course(root.getBoolean("reviewed"), root.getJSONArray("sources").strings(), modules).also { loaded = it }
        }
    }
}
