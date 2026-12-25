package app.rafiq.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.Part
import app.rafiq.data.Usage
import app.rafiq.data.UsageReport
import app.rafiq.data.UsageWeek
import app.rafiq.data.report
import app.rafiq.domain.Profile
import app.rafiq.domain.Settings
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val Part.label: Int @StringRes get() = when (this) {
    Part.PRAYER_TIMES -> R.string.tab_prayer
    Part.PRAYER_GUIDE -> R.string.guide_title
    Part.QURAN -> R.string.tab_quran
    Part.MEMORIZE -> R.string.memo_title
    Part.INVOCATIONS -> R.string.invocations
    Part.TASBIH -> R.string.tasbih
    Part.COURSE -> R.string.course_title
    Part.NAMES -> R.string.names_title
    Part.TRACKING -> R.string.tab_tracking
    Part.WEEK -> R.string.act_week
    Part.GARDEN -> R.string.garden
    Part.RAMADAN -> R.string.ramadan_title
    Part.HAJJ -> R.string.hajj_title
    Part.QIBLA -> R.string.tab_qibla
}

/** Posée une fois. Les deux réponses ont la même place et la même forme : refuser est aussi simple qu'accepter. */
@Composable
fun ConsentScreen(onAnswer: (Boolean) -> Unit) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.usage_ask), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineMedium)
        Explanation()
        Small(stringResource(R.string.usage_child))
    }
    Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp)) {
        OutlinedButton({ onAnswer(false) }, Modifier.weight(1f)) { Text(stringResource(R.string.usage_no)) }
        OutlinedButton({ onAnswer(true) }, Modifier.weight(1f)) { Text(stringResource(R.string.usage_yes)) }
    }
}

@Composable
private fun Explanation() {
    Text(stringResource(R.string.usage_intro), style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.usage_counted), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.usage_counted_d))
    Text(stringResource(R.string.usage_never), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.usage_never_d))
    Notice(stringResource(R.string.usage_unsent))
}

/** Dans les réglages : voir exactement ce qui est compté, le partager soi-même, ou tout arrêter. */
@Composable
fun UsageScreen(usage: Usage, settings: Settings, lessons: Int, onConsent: (Boolean) -> Unit, onBack: () -> Unit) = Page(R.string.usage, onBack) {
    val context = LocalContext.current
    if (usage.consent != true) {
        Explanation()
        Button({ onConsent(true) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.usage_start)) }
        return@Page
    }
    Text(stringResource(R.string.usage_on), style = MaterialTheme.typography.bodyLarge)
    val shown = @Composable { title: Int, week: UsageWeek ->
        val lines = usage.report(week, settings, lessons, context.version()).lines()
        SectionTitle(stringResource(title), Modifier.padding(start = 4.dp, top = 8.dp))
        Panel {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { Text(it) }
                val heading = stringResource(R.string.usage)
                OutlinedButton({ context.share((listOf(heading) + lines).joinToString("\n")) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.usage_share))
                }
            }
        }
    }
    usage.last?.let { shown(R.string.usage_last, it) }
    usage.current?.let { shown(R.string.usage_current, it) }
    Notice(stringResource(R.string.usage_unsent))
    Text(stringResource(R.string.usage_never), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.usage_never_d))
    OutlinedButton({ onConsent(false) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.usage_stop)) }
}

@Composable
private fun UsageReport.lines(): List<String> {
    val none = stringResource(R.string.usage_none)
    val opened = parts.map { stringResource(it.label) }.joinToString(", ").ifEmpty { none }
    return listOf(
        stringResource(R.string.usage_week, week.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH))),
        stringResource(R.string.usage_days, days),
        stringResource(R.string.usage_parts, opened),
        stringResource(R.string.usage_seniority, seniority.text()),
        stringResource(R.string.usage_lessons, lessons.text()),
        stringResource(R.string.usage_profile, stringResource(Profile.valueOf(profile).labels.first)),
        stringResource(R.string.usage_country, Locale("", country).getDisplayCountry(Locale.FRENCH).ifEmpty { none }),
        stringResource(R.string.usage_version, version),
    )
}

@Composable
private fun IntRange.text() = when {
    first == last -> "$first"
    last == Int.MAX_VALUE -> stringResource(R.string.usage_or_more, first)
    else -> stringResource(R.string.usage_between, first, last)
}

private val questions = listOf(R.string.feedback_missing, R.string.feedback_hard, R.string.feedback_best, R.string.feedback_error)

/** Sur l'accueil, une fois par mois au plus. */
@Composable
fun FeedbackCard(question: Int, onOpen: () -> Unit, onLater: () -> Unit) = Surface(
    Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(18.dp)) {
        Text(stringResource(R.string.feedback), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(questions[question % questions.size]))
        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            Button(onOpen) { Text(stringResource(R.string.feedback_answer)) }
            TextButton(onLater) { Text(stringResource(R.string.later)) }
        }
    }
}

/** La réponse n'est ni gardée ni envoyée par Rafiq : la personne la partage par l'application de son choix. */
@Composable
fun FeedbackScreen(question: Int, onShared: () -> Unit, onBack: () -> Unit) = Page(R.string.feedback, onBack) {
    val context = LocalContext.current
    var index by rememberSaveable { mutableIntStateOf(question % questions.size) }
    var answer by rememberSaveable { mutableStateOf("") }
    val asked = stringResource(questions[index])
    Text(asked, style = MaterialTheme.typography.titleLarge)
    OutlinedTextField(
        answer, { answer = it.take(1000) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.feedback_yours)) }, minLines = 4,
    )
    Small(stringResource(R.string.feedback_note))
    val heading = stringResource(R.string.feedback_heading, context.version())
    Button({
        context.share("$heading\n$asked\n\n${answer.trim()}")
        onShared()
    }, Modifier.fillMaxWidth(), enabled = answer.isNotBlank()) { Text(stringResource(R.string.feedback_share)) }
    TextButton({ index = (index + 1) % questions.size }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.feedback_other)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(@StringRes title: Int, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(topBar = {
        TopAppBar({ Text(stringResource(title)) }, navigationIcon = {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        })
    }) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

private fun Context.version() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

private fun Context.share(text: String) =
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

/** La carte n'apparaît qu'à partir du jour prévu. */
fun Usage.asksOn(day: LocalDate) = askFrom != null && day.toEpochDay() >= askFrom
