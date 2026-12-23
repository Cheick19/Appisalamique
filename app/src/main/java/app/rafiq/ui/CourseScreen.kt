package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Course
import app.rafiq.data.CourseLesson
import app.rafiq.data.CourseModule
import app.rafiq.data.CoursePage
import app.rafiq.data.Question
import app.rafiq.data.VerseRef
import kotlinx.coroutines.launch

@Composable
private fun rememberCourse(): Course? {
    val context = LocalContext.current
    val course by produceState<Course?>(null) { value = Course.load(context) }
    return course
}

/** Carte d'entrée vers le parcours, avec la prochaine leçon. */
@Composable
fun CourseCard(done: Set<String>, onClick: () -> Unit) {
    val next = rememberCourse()?.next(done)
    EntryCard(
        painterResource(R.drawable.ic_school), stringResource(R.string.course_title),
        next?.let { stringResource(R.string.course_next, it.title) } ?: stringResource(R.string.course_card), onClick,
    )
}

/** [start] : leçon à ouvrir directement, null pour le parcours. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseScreen(start: String?, done: Set<String>, onDone: (String) -> Unit, onBack: () -> Unit) {
    var moduleId by rememberSaveable { mutableStateOf<String?>(null) }
    var lessonId by rememberSaveable { mutableStateOf(start) }
    val back = {
        when {
            lessonId != null -> lessonId = null
            moduleId != null -> moduleId = null
            else -> onBack()
        }
    }
    BackHandler(onBack = back)

    val course = rememberCourse()
    val module = course?.modules?.firstOrNull { it.id == moduleId }
    val lesson = course?.lessons?.firstOrNull { it.id == lessonId }
    fun open(l: CourseLesson) {
        moduleId = course?.modules?.first { l in it.lessons }?.id
        lessonId = l.id
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(lesson?.title ?: module?.title ?: stringResource(R.string.course_title)) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        when {
            course == null -> Unit
            lesson != null -> key(lesson.id) {
                LessonPages(lesson, course.after(lesson), padding, { onDone(lesson.id) }, ::open) { lessonId = null }
            }
            module != null -> Lessons(module, done, padding, ::open)
            else -> Modules(course, done, padding, ::open) { moduleId = it.id }
        }
    }
}

@Composable
private fun Modules(
    course: Course, done: Set<String>, padding: PaddingValues, onLesson: (CourseLesson) -> Unit, onOpen: (CourseModule) -> Unit,
) = Column(
    Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    val count = course.lessons.count { it.id in done }
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.course_progress, count, course.lessons.size))
        LinearProgressIndicator({ count.toFloat() / course.lessons.size }, Modifier.fillMaxWidth(), drawStopIndicator = {})
    }
    val next = course.next(done)
    if (next == null) Notice(stringResource(R.string.course_all_done))
    else EntryCard(
        painterResource(R.drawable.ic_school),
        stringResource(if (count == 0) R.string.course_start else R.string.course_continue), next.title,
    ) { onLesson(next) }
    Panel {
        course.modules.forEach { m ->
            NavRow(
                m.title, stringResource(R.string.course_module, m.summary, m.lessons.count { it.id in done }, m.lessons.size), m.image,
            ) { onOpen(m) }
        }
    }
    if (!course.reviewed) Notice(stringResource(R.string.course_unreviewed))
    Small(stringResource(R.string.guide_sources) + "\n" + course.sources.joinToString("\n"), Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun Lessons(module: CourseModule, done: Set<String>, padding: PaddingValues, onOpen: (CourseLesson) -> Unit) = Column(
    Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
) {
    Panel {
        module.lessons.forEach { l ->
            NavRow(l.title, if (l.id in done) stringResource(R.string.course_read, l.summary) else l.summary, l.image) { onOpen(l) }
        }
    }
}

/** Les pages de la leçon, puis une question par écran, puis le bilan. */
@Composable
private fun LessonPages(
    lesson: CourseLesson, following: CourseLesson?, padding: PaddingValues,
    onDone: () -> Unit, onNext: (CourseLesson) -> Unit, onClose: () -> Unit,
) {
    val first = lesson.pages.size
    val end = first + lesson.quiz.size
    var answers by rememberSaveable { mutableStateOf(List(lesson.quiz.size) { -1 }) }
    val pager = rememberPagerState { end + 1 }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val waiting = page in first until end && answers[page - first] < 0
    LaunchedEffect(pager.settledPage) { if (pager.settledPage == end) onDone() }

    Column(Modifier.padding(padding).fillMaxSize()) {
        LinearProgressIndicator(
            { (page + 1f) / (end + 1) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), drawStopIndicator = {},
        )
        HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = !waiting) { index ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                when {
                    index < first -> PageContent(lesson.pages[index])
                    index < end -> {
                        val q = index - first
                        Quiz(lesson.quiz[q], q + 1, lesson.quiz.size, answers[q]) { choice ->
                            answers = answers.toMutableList().also { it[q] = choice }
                        }
                    }
                    else -> Summary(lesson.quiz.indices.count { answers[it] == lesson.quiz[it].answer }, lesson.quiz.size, onClose)
                }
            }
        }
        PagerButtons(
            previous = if (page == 0) null else ({ scope.launch { pager.animateScrollToPage(page - 1) } }),
            label = stringResource(
                when {
                    page < end -> R.string.guide_next
                    following != null -> R.string.course_next_lesson
                    else -> R.string.guide_done
                },
            ),
            enabled = !waiting,
        ) {
            when {
                page < end -> scope.launch { pager.animateScrollToPage(page + 1) }
                following != null -> onNext(following)
                else -> onClose()
            }
        }
    }
}

@Composable
private fun PageContent(page: CoursePage) {
    Illustrations(page.images, Modifier.fillMaxWidth().height(150.dp).padding(bottom = 16.dp))
    SectionTitle(page.title)
    Text(page.body, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
    page.verse?.let { VerseBlock(it) }
    page.recitations.forEach { RecitationBlock(it) }
    page.source?.let { Small(stringResource(R.string.course_source, it), Modifier.padding(top = 12.dp)) }
}

@Composable
fun VerseBlock(ref: VerseRef) {
    val quran = rememberQuran() ?: return
    val verses = quran.verses(ref.surah).list
    val meanings = quran.meanings(ref.surah)
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(ref.verses.joinToString(" ") { verseText(verses[it - 1], it) }, Modifier.fillMaxWidth(), style = arabic)
        ref.verses.forEach { n ->
            val meaning = meanings[n - 1]
            Text(if (ref.verses.count() > 1) "$n. ${meaning.text}" else meaning.text, style = MaterialTheme.typography.bodyLarge)
            meaning.notes?.let { Footnotes(it) }
        }
        val name = quran.surah(ref.surah).name
        val (from, to) = ref.verses.first to ref.verses.last
        Small(
            if (from == to) stringResource(R.string.course_verse, name, ref.surah, from)
            else stringResource(R.string.course_verses, name, ref.surah, from, to),
        )
    }
}

@Composable
private fun Quiz(question: Question, number: Int, total: Int, answer: Int, onAnswer: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Small(stringResource(R.string.quiz_number, number, total))
    SectionTitle(question.text, Modifier.padding(top = 4.dp, bottom = 16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        question.options.forEachIndexed { i, option ->
            val right = answer >= 0 && i == question.answer
            val wrong = answer == i && !right
            Surface(
                { onAnswer(i) }, Modifier.fillMaxWidth(), enabled = answer < 0, shape = RoundedCornerShape(16.dp),
                color = if (right) scheme.primaryContainer else scheme.surfaceContainer,
                border = BorderStroke(if (right || wrong) 2.dp else 1.dp, if (right) scheme.primary else if (wrong) scheme.tertiary else scheme.outlineVariant),
            ) {
                Row(
                    Modifier.heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(option, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    if (right) Icon(Icons.Default.CheckCircle, stringResource(R.string.quiz_right_option), tint = scheme.primary)
                    if (wrong) Icon(Icons.Default.Clear, stringResource(R.string.quiz_your_answer), tint = scheme.tertiary)
                }
            }
        }
    }
    Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        if (answer >= 0) Column(Modifier.padding(top = 18.dp)) {
            Text(
                stringResource(if (answer == question.answer) R.string.quiz_right else R.string.quiz_wrong),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(question.why, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Summary(right: Int, total: Int, onClose: () -> Unit) {
    Illustration("fine", Modifier.fillMaxWidth().height(150.dp).padding(bottom = 16.dp))
    SectionTitle(stringResource(R.string.course_lesson_done))
    Text(stringResource(R.string.quiz_score, right, total), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
    Text(
        stringResource(if (right == total) R.string.quiz_all_right else R.string.quiz_retry),
        Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge,
    )
    TextButton(onClose, Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.course_back)) }
}
