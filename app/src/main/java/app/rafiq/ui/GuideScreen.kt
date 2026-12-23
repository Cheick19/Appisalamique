package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.annotation.StringRes
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rafiq.R
import app.rafiq.data.Guide
import app.rafiq.data.Lesson
import app.rafiq.data.Rank
import app.rafiq.data.Recitation
import app.rafiq.data.Step
import app.rafiq.domain.School
import kotlinx.coroutines.launch

internal val arabic = TextStyle(
    fontFamily = FontFamily(Font(R.font.amiri_quran)), fontSize = 25.sp, lineHeight = 52.sp,
    textDirection = TextDirection.Rtl, textAlign = TextAlign.Start, localeList = LocaleList("ar"),
)

@Composable
fun HajjCard(onClick: () -> Unit) = EntryCard(
    painterResource(R.drawable.ic_kaaba), stringResource(R.string.hajj_title), stringResource(R.string.hajj_card), onClick,
)

/** Carte d'entrée vers le guide. */
@Composable
fun GuideCard(onClick: () -> Unit) = EntryCard(
    painterResource(R.drawable.ic_mosque), stringResource(R.string.guide_title), stringResource(R.string.guide_card), onClick,
)

@Composable
fun EntryCard(icon: Painter, title: String, summary: String, onClick: () -> Unit) = Surface(
    onClick, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer,
) {
    Row(
        Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(file: String, @StringRes title: Int, school: School, onBack: () -> Unit) {
    val context = LocalContext.current
    val guide = remember { Guide.load(context, file) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val lesson = guide.lessons.firstOrNull { it.id == openId }
    val back = { if (lesson != null) openId = null else onBack() }
    BackHandler(onBack = back)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(lesson?.title ?: stringResource(title)) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        when {
            lesson == null -> LessonList(guide, school, padding) { openId = it.id }
            lesson.guided -> GuidedLesson(lesson, padding) { openId = null }
            else -> ReadLesson(lesson, padding)
        }
    }
}

@Composable
private fun LessonList(guide: Guide, school: School, padding: PaddingValues, onOpen: (Lesson) -> Unit) = Column(
    Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    Text(
        if (school == School.MALIKI) stringResource(R.string.guide_school)
        else stringResource(R.string.guide_other_school, stringResource(school.labels.first).lowercase()),
        Modifier.padding(horizontal = 4.dp),
    )
    if (!guide.reviewed) Notice(stringResource(R.string.guide_unreviewed))
    guide.lessons.groupBy { it.section }.forEach { (section, lessons) ->
        section?.let { SectionTitle(it, Modifier.padding(start = 4.dp, top = 6.dp)) }
        Panel { lessons.forEach { NavRow(it.title, it.summary, it.image) { onOpen(it) } } }
    }
    Small(stringResource(R.string.guide_sources) + "\n" + guide.sources.joinToString("\n"), Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun ReadLesson(lesson: Lesson, padding: PaddingValues) = Column(
    Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    lesson.steps.forEach { step ->
        Panel {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                if (step.images.isNotEmpty()) {
                    val height = if (step.images.size > 1) 80.dp else 130.dp
                    Illustrations(step.images, Modifier.fillMaxWidth().height(height).padding(bottom = 10.dp))
                }
                StepContent(step)
            }
        }
    }
    lesson.note?.let { Notice(it) }
}

@Composable
private fun GuidedLesson(lesson: Lesson, padding: PaddingValues, onDone: () -> Unit) {
    val pages = lesson.steps.size + if (lesson.note != null) 1 else 0
    val pager = rememberPagerState { pages }
    val scope = rememberCoroutineScope()

    KeepScreenOn()

    Column(Modifier.padding(padding).fillMaxSize()) {
        LinearProgressIndicator(
            { (pager.currentPage + 1f) / pages }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), drawStopIndicator = {},
        )
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                val step = lesson.steps.getOrNull(page)
                if (step == null) {
                    SectionTitle(stringResource(R.string.guide_remember), Modifier.padding(bottom = 12.dp))
                    Text(lesson.note.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                } else {
                    if (step.images.isNotEmpty()) {
                        val height = if (step.images.size > 2) 100.dp else 200.dp
                        Illustrations(step.images, Modifier.fillMaxWidth().height(height).padding(bottom = 16.dp))
                    }
                    Small(stringResource(R.string.guide_step, page + 1, lesson.steps.size))
                    StepContent(step)
                }
            }
        }
        val page = pager.currentPage
        PagerButtons(
            previous = if (page == 0) null else ({ scope.launch { pager.animateScrollToPage(page - 1) } }),
            label = stringResource(if (page == pages - 1) R.string.guide_done else R.string.guide_next),
        ) { if (page == pages - 1) onDone() else scope.launch { pager.animateScrollToPage(page + 1) } }
    }
}

@Composable
fun PagerButtons(previous: (() -> Unit)?, label: String, enabled: Boolean = true, onNext: () -> Unit) = Row(
    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    OutlinedButton({ previous?.invoke() }, Modifier.weight(1f), enabled = previous != null) {
        Text(stringResource(R.string.guide_previous))
    }
    Button(onNext, Modifier.weight(1f), enabled = enabled) { Text(label) }
}

/** On suit ces pages les mains mouillées ou en priant : l'écran doit rester allumé. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
fun NavRow(title: String, summary: String, image: String? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 18.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    image?.let { Illustration(it, Modifier.size(64.dp, 44.dp)) }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StepContent(step: Step) {
    SectionTitle(step.title)
    step.rank?.let {
        Text(
            stringResource(it.label), Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary,
        )
    }
    if (step.body.isNotEmpty()) Text(step.body, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
    step.counter?.let { key(it.id) { CounterBlock(it) } }
    step.verse?.let { VerseBlock(it) }
    // Sans dessin pour l'étape, chaque texte montre la position dans laquelle on le dit.
    step.recitations.forEach { RecitationBlock(it, image = it.image.takeIf { step.images.isEmpty() }) }
    step.source?.let { Small(it, Modifier.padding(top = 12.dp)) }
}

@Composable
fun RecitationBlock(r: Recitation, source: String = r.source, image: String? = null) = Column(
    Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    image?.let { Illustration(it, Modifier.fillMaxWidth().height(110.dp)) }
    Text(r.title, style = MaterialTheme.typography.titleMedium)
    r.track?.let { ListenButtons(it, r.title) }
    Text(r.arabic, Modifier.fillMaxWidth(), style = arabic)
    Text(r.phonetic, style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic))
    Text(r.meaning, style = MaterialTheme.typography.bodyMedium)
    r.footnotes?.let { Footnotes(it) }
    r.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Small(source)
}

private val Rank.label
    get() = when (this) {
        Rank.OBLIGATORY -> R.string.rank_obligatory
        Rank.SUNNA -> R.string.rank_sunna
        Rank.RECOMMENDED -> R.string.rank_recommended
    }

@Composable
fun Notice(text: String) = Text(
    text,
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp),
    color = MaterialTheme.colorScheme.onPrimaryContainer,
)

@Composable
fun Small(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)
