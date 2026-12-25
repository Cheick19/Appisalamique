package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.rafiq.R
import app.rafiq.data.Part
import app.rafiq.data.DayStep
import app.rafiq.data.Guide
import app.rafiq.data.daySteps
import app.rafiq.domain.Act
import app.rafiq.domain.Grove
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Reminders
import app.rafiq.domain.weekOf
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate

private enum class Tab(@StringRes val label: Int) {
    TODAY(R.string.tab_today), PRAYER(R.string.tab_prayer), QURAN(R.string.tab_quran), TRACKING(R.string.tab_tracking), QIBLA(R.string.tab_qibla)
}

@Composable
private fun TabIcon(tab: Tab) = when (tab) {
    Tab.TODAY -> Icon(Icons.Default.Home, null)
    Tab.PRAYER -> Icon(painterResource(R.drawable.ic_mosque), null)
    Tab.QURAN -> Icon(painterResource(R.drawable.ic_book), null)
    Tab.TRACKING -> Icon(Icons.Default.CheckCircle, null)
    Tab.QIBLA -> Icon(painterResource(R.drawable.ic_compass), null)
}

/** Heure courante, rafraîchie au retour dans l'application puis chaque début de minute. */
@Composable
private fun rememberNow(): State<Instant> {
    val owner = LocalLifecycleOwner.current
    return produceState(Instant.now(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = Instant.now()
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }
}

/** L'application, et l'apprentissage d'une invocation, qui s'ouvre par-dessus sans rien perdre de l'écran d'où l'on vient. */
@Composable
fun RafiqRoot(model: MainViewModel) {
    // Fermé, ouvert sur la liste (""), ou sur un texte.
    var learning by rememberSaveable { mutableStateOf<String?>(null) }
    val memos by model.textMemos.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val requested by model.requested.collectAsStateWithLifecycle()
    LaunchedEffect(requested) { if (requested != null) learning = null }
    LaunchedEffect(learning) { if (learning != null) model.noteUsage(today, Part.INVOCATIONS) }
    val learn = Learn(memos.values.count { it.isDue(today) }) { learning = it.orEmpty() }
    Box {
        Box(if (learning == null) Modifier else Modifier.clearAndSetSemantics {}) {
            CompositionLocalProvider(LocalLearn provides learn) { Screens(model) }
        }
        learning?.let { id ->
            val surahs by model.memos.collectAsStateWithLifecycle()
            Surface(Modifier.fillMaxSize()) {
                LearnScreen(
                    id, memos, surahs, today, model::saveTextMemo, model::removeTextMemo, { model.saveMemo(it) }, { model.removeMemo(it) },
                ) { learning = null }
            }
        }
    }
}

@Composable
private fun Screens(model: MainViewModel) {
    val loaded by model.settings.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize()) {
        val settings = loaded ?: return@Surface
        if (!settings.onboarded) {
            OnboardingScreen(onDone = { chosen -> model.updateSettings { chosen.copy(onboarded = true) } })
            return@Surface
        }

        val answered by model.usage.collectAsStateWithLifecycle()
        val usage = answered ?: return@Surface
        val now by rememberNow()
        val day = remember(now, settings) { PrayerCalculator.worshipDate(now, settings) }
        LaunchedEffect(day) { model.showDay(day) }

        val logs by model.logs.collectAsStateWithLifecycle()
        val acts by model.actsDone.collectAsStateWithLifecycle()
        val remaining by model.remaining.collectAsStateWithLifecycle()
        var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
        var showSettings by rememberSaveable { mutableStateOf(false) }
        var showUsage by rememberSaveable { mutableStateOf(false) }
        var showFeedback by rememberSaveable { mutableStateOf(false) }
        var showGuide by rememberSaveable { mutableStateOf(false) }
        var showHajj by rememberSaveable { mutableStateOf(false) }
        var showCourse by rememberSaveable { mutableStateOf(false) }
        // Leçon ouverte directement depuis le chemin du jour.
        var lesson by rememberSaveable { mutableStateOf<String?>(null) }
        var showPractice by rememberSaveable { mutableStateOf(false) }
        var showMood by rememberSaveable { mutableStateOf(false) }
        var showGarden by rememberSaveable { mutableStateOf(false) }
        var showTasbih by rememberSaveable { mutableStateOf(false) }
        // Bilan de la semaine ouvert : son vendredi, en jours.
        var week by rememberSaveable { mutableStateOf<Long?>(null) }
        val openWeek = { start: LocalDate -> week = start.toEpochDay() }
        var showRamadan by rememberSaveable { mutableStateOf(false) }
        // Mémorisation : fermée, ouverte sur la liste, ou sur une sourate à réviser.
        var showMemorize by rememberSaveable { mutableStateOf(false) }
        var memorizeSurah by rememberSaveable { mutableStateOf<Int?>(null) }
        val openMemorize = { id: Int? -> memorizeSurah = id; showMemorize = true }
        val openStep = { step: DayStep ->
            when (step.act) {
                Act.LEARN_SURAH -> openMemorize(step.surah)
                Act.LEARN_LESSON -> { lesson = step.lesson; showCourse = true }
                else -> showPractice = true
            }
        }
        val memos by model.memos.collectAsStateWithLifecycle()
        val today = now.atZone(settings.place.zone).toLocalDate()
        val fastsToMakeUp by model.fastsToMakeUp.collectAsStateWithLifecycle()
        // Nom d'Allah ouvert depuis la carte du jour.
        var name by rememberSaveable { mutableStateOf<Int?>(null) }
        val lessonsDone by model.lessonsDone.collectAsStateWithLifecycle()
        // Gardées ici pour ne pas être relues à chaque retour sur l'accueil.
        val steps = rememberDaySteps(memos, lessonsDone, day, today)

        // Sourate ouverte, et verset où commencer.
        var surah by rememberSaveable { mutableStateOf<Int?>(null) }
        var verse by rememberSaveable { mutableIntStateOf(1) }
        val openSurah = { id: Int, from: Int -> surah = id; verse = from }
        val lastRead by model.lastRead.collectAsStateWithLifecycle()
        val readingPlan = @Composable { compact: Boolean ->
            val plan by model.readingPlan.collectAsStateWithLifecycle()
            ReadingPlanPanel(compact, plan, lastRead, { model.setReadingPlan(it) }, openSurah)
        }

        // Écran des invocations : fermé, ouvert sur la liste, ou ouvert sur un acte du programme.
        var showInvocations by rememberSaveable { mutableStateOf(false) }
        var invocationsOf by rememberSaveable { mutableStateOf<Act?>(null) }
        val openInvocations = { act: Act? -> invocationsOf = act; showInvocations = true }

        val context = LocalContext.current
        val requested by model.requested.collectAsStateWithLifecycle()
        LaunchedEffect(requested) {
            val (act, place) = requested ?: return@LaunchedEffect
            showSettings = false
            showUsage = false
            showFeedback = false
            showGuide = false
            showHajj = false
            showCourse = false
            showMemorize = false
            name = null
            surah = null
            tab = Tab.TODAY
            showPractice = false
            showTasbih = false
            showGarden = false
            showMood = false
            week = null
            showRamadan = act == Act.FAST_RAMADAN
            showInvocations = false
            // Le contenu est relu au moment d'ouvrir : il a pu changer depuis la notification.
            if (act == null) place?.let { openSurah(it.surah, it.verse) }
            else if (act in Reminders.path) context.daySteps().firstOrNull { it.act == act }?.let(openStep)
            else if (act == Act.WEEK_REVIEW) openWeek(weekOf(PrayerCalculator.worshipDate(Instant.now(), settings)).minusWeeks(1))
            else if (!showRamadan) openInvocations(act)
            model.requested.value = null
        }

        // Garde la position de chaque onglet quand un écran s'ouvre par-dessus.
        val screens = rememberSaveableStateHolder()

        if (usage.consent == null) {
            ConsentScreen { model.setConsent(it) }
            return@Surface
        }
        val part = when {
            // Les réglages et « Comment allez-vous ? » ne sont pas comptés. Même ordre que les écrans ci-dessous.
            showUsage || showFeedback || showSettings || showMood -> null
            showGuide -> Part.PRAYER_GUIDE
            showHajj -> Part.HAJJ
            showCourse -> Part.COURSE
            showPractice -> null
            showTasbih -> Part.TASBIH
            week != null -> Part.WEEK
            showMemorize -> Part.MEMORIZE
            name != null -> Part.NAMES
            surah != null -> Part.QURAN
            showRamadan -> Part.RAMADAN
            showInvocations -> Part.INVOCATIONS
            showGarden -> Part.GARDEN
            else -> when (tab) {
                Tab.TODAY -> null
                Tab.PRAYER -> Part.PRAYER_TIMES
                Tab.QURAN -> Part.QURAN
                Tab.TRACKING -> Part.TRACKING
                Tab.QIBLA -> Part.QIBLA
            }
        }
        LaunchedEffect(usage.consent, today, part) { model.noteUsage(today, part) }
        LaunchedEffect(Unit) { model.planQuestion(today) }

        if (showUsage) {
            UsageScreen(usage, settings, lessonsDone.size, { model.setConsent(it) }, onBack = { showUsage = false })
            return@Surface
        }
        if (showFeedback) {
            FeedbackScreen(usage.question, { model.nextQuestion(today) }, onBack = { showFeedback = false })
            return@Surface
        }
        if (showSettings) {
            BackHandler { showSettings = false }
            SettingsScreen(settings, model::updateSettings, { showUsage = true }, { showFeedback = true }, onBack = { showSettings = false })
            return@Surface
        }
        if (showGuide) {
            GuideScreen(Guide.PRAYER, R.string.guide_title, settings.school, onBack = { showGuide = false })
            return@Surface
        }
        if (showHajj) {
            GuideScreen(Guide.HAJJ, R.string.hajj_title, settings.school, onBack = { showHajj = false })
            return@Surface
        }
        if (showCourse) {
            key(lesson) { CourseScreen(lesson, lessonsDone, model::finishLesson, onBack = { showCourse = false }) }
            return@Surface
        }
        if (showPractice) {
            PracticeScreen(day, Act.PRACTICE in acts, { model.setAct(day, Act.PRACTICE, it) }, onBack = { showPractice = false })
            return@Surface
        }
        if (showMood) {
            MoodScreen({ model.deedDone() }, onBack = { showMood = false })
            return@Surface
        }
        if (showTasbih) {
            TasbihScreen(day, { model.zikrDone(it) }, onBack = { showTasbih = false })
            return@Surface
        }
        week?.let {
            // Lu : la notification du vendredi n'a plus à venir.
            LaunchedEffect(day) { model.setAct(day, Act.WEEK_REVIEW, true) }
            WeekScreen(day, LocalDate.ofEpochDay(it), model::week, { start, goal -> model.setGoal(start, goal) }, onBack = { week = null })
            return@Surface
        }
        if (showMemorize) {
            key(memorizeSurah) {
                MemorizeScreen(memorizeSurah, memos, today, { model.saveMemo(it) }, { model.removeMemo(it) }, onBack = { showMemorize = false })
            }
            return@Surface
        }
        name?.let {
            val known by model.namesKnown.collectAsStateWithLifecycle()
            NamesScreen(it, known, model::setNameKnown, onBack = { name = null })
            return@Surface
        }
        surah?.let {
            val french by model.showTranslation.collectAsStateWithLifecycle()
            SurahScreen(it, verse, french, model::setShowTranslation, onRead = model::setLastRead, onBack = { surah = null })
            return@Surface
        }
        // Après la sourate : le plan de lecture l'ouvre par-dessus cet écran.
        if (showRamadan) screens.SaveableStateProvider("ramadan") {
            val fasts by model.fastLogs.collectAsStateWithLifecycle()
            RamadanScreen(
                now, settings, fasts, fastsToMakeUp,
                onFast = { date, status -> model.setFast(date, status) },
                onMadeUp = { model.makeUpFast() },
                onSetRemaining = { model.setFastsToMakeUp(it) },
                onSettings = { showSettings = true },
                onBack = { showRamadan = false; screens.removeState("ramadan") },
                readingPlan = { readingPlan(false) },
            )
        }
        if (showRamadan) return@Surface
        if (showInvocations) {
            key(invocationsOf) {
                InvocationsScreen(
                    invocationsOf, settings.profile,
                    onDone = { model.setAct(day, it, true) },
                    onBack = { showInvocations = false },
                )
            }
            return@Surface
        }
        // En dernier : ce que l'on ouvre depuis le jardin y ramène.
        if (showGarden) {
            val gardens by model.gardens.collectAsStateWithLifecycle()
            gardens?.let { all ->
                GardenScreen(all, now, day, settings, onGrow = { grove ->
                    when (grove) {
                        Grove.TREES -> { showGarden = false; tab = Tab.TRACKING }
                        Grove.FLOWERS -> openInvocations(null)
                        Grove.RIVER -> { showGarden = false; tab = Tab.QURAN }
                        Grove.LIGHTS -> { lesson = null; showCourse = true }
                        Grove.WORKS -> showPractice = true
                        Grove.PALMS -> showRamadan = true
                    }
                }, onBack = { showGarden = false })
            }
            return@Surface
        }
        BackHandler(tab != Tab.TODAY) { tab = Tab.TODAY }

        Scaffold(
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { TabIcon(it) },
                            label = { Text(stringResource(it.label), maxLines = 1) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                screens.SaveableStateProvider(tab) {
                    when (tab) {
                        Tab.TODAY -> TodayScreen(
                            now, day, settings, logs, acts,
                            onStatus = model::setStatus,
                            onAct = { act, done -> model.setAct(day, act, done) },
                            onSettings = { showSettings = true },
                            onGuide = { showGuide = true },
                            onInvocations = openInvocations,
                            onQuran = { tab = Tab.QURAN },
                            lessonsDone = lessonsDone,
                            onCourse = { lesson = null; showCourse = true },
                            onName = { name = it },
                            fastsToMakeUp = fastsToMakeUp.total,
                            onRamadan = { showRamadan = true },
                            onHajj = { showHajj = true },
                            path = {
                                val done by model.pathWeek.collectAsStateWithLifecycle()
                                DayPathPanel(steps, acts, day, done, openStep)
                                val current by model.currentWeek.collectAsStateWithLifecycle()
                                WeekCard(day, current, openWeek)
                                MoodCard { showMood = true }
                                val gardens by model.gardens.collectAsStateWithLifecycle()
                                gardens?.let { GardenCard(it, now, settings) { showGarden = true } }
                                if (usage.asksOn(today)) FeedbackCard(usage.question, { showFeedback = true }) { model.nextQuestion(today) }
                            },
                            onTasbih = { showTasbih = true },
                            onKahf = { openSurah(18, 1) },
                        )
                        Tab.PRAYER -> TimesScreen(
                            now, settings,
                            onSettings = { showSettings = true },
                            onGuide = { showGuide = true },
                            onInvocations = { openInvocations(null) },
                            onTasbih = { showTasbih = true },
                            onHajj = { showHajj = true },
                        )
                        Tab.QURAN -> {
                            QuranScreen(lastRead, openSurah, onMemorize = { openMemorize(null) }, { readingPlan(true) })
                        }
                        Tab.TRACKING -> TrackingScreen(
                            now, day, settings, logs, remaining,
                            onStatus = model::setStatus,
                            onMadeUp = { model.makeUpOne(it) },
                            onSetRemaining = { p, n -> model.setRemaining(p, n) },
                            onWeek = { openWeek(weekOf(day).minusWeeks(1)) },
                            onRamadan = { showRamadan = true },
                        )
                        Tab.QIBLA -> QiblaScreen(settings.place)
                    }
                }
            }
        }
    }
}
