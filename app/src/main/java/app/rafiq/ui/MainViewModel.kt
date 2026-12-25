package app.rafiq.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.rafiq.alarm.Notifications
import app.rafiq.alarm.PrayerScheduler
import app.rafiq.data.ActDone
import app.rafiq.data.FastLog
import app.rafiq.data.FastStatus
import app.rafiq.data.Learned
import app.rafiq.data.MemoRow
import app.rafiq.data.TextMemoRow
import app.rafiq.data.PrayerLog
import app.rafiq.data.PrayerStatus
import app.rafiq.data.Part
import app.rafiq.data.Progress
import app.rafiq.data.Usage
import app.rafiq.data.gardenFlow
import app.rafiq.data.ReadingPlan
import app.rafiq.data.VersePlace
import app.rafiq.data.WeekGoal
import app.rafiq.data.WeekStats
import app.rafiq.domain.Act
import app.rafiq.domain.Goal
import app.rafiq.domain.Memo
import app.rafiq.domain.Prayer
import app.rafiq.domain.Reminders
import app.rafiq.domain.Settings
import app.rafiq.domain.weekOf
import app.rafiq.rafiq
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

typealias Logs = Map<Pair<Long, Prayer>, PrayerStatus>

data class Request(val act: Act? = null, val verse: VersePlace? = null)

data class Remaining(val total: Int, val fromJournal: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = app.rafiq.settings
    private val journal = app.rafiq.journal
    private val fasts = app.rafiq.fasts
    private val memoTable = app.rafiq.memos
    private val weeks = app.rafiq.weeks
    private val whileVisible = SharingStarted.WhileSubscribed(5_000)

    /** null tant que les réglages ne sont pas lus, pour ne pas afficher l'accueil à tort. */
    val settings = store.settings.stateIn(viewModelScope, whileVisible, null as Settings?)

    private val day = MutableStateFlow<LocalDate?>(null)

    val logs = day.filterNotNull()
        .flatMapLatest { journal.logsSince(it.toEpochDay() - 60) }
        .map { list -> list.associate { (it.epochDay to it.prayer) to it.status } }
        .stateIn(viewModelScope, whileVisible, emptyMap())

    val actsDone = day.filterNotNull()
        .flatMapLatest { journal.actsOn(it.toEpochDay()) }
        .map { list -> list.map { it.act }.toSet() }
        // Le jeûne du Ramadan a son propre journal.
        .let { acts -> combine(acts, day, fasts.logs()) { done, date, logs ->
            if (logs.any { it.epochDay == date?.toEpochDay() && it.status == FastStatus.FASTED }) done + Act.FAST_RAMADAN else done
        } }
        .stateIn(viewModelScope, whileVisible, emptySet())

    val remaining = combine(journal.backlog(), journal.missedCounts()) { old, missed ->
        Prayer.entries.associateWith { p ->
            val noted = missed.firstOrNull { it.prayer == p }?.count ?: 0
            Remaining((old.firstOrNull { it.prayer == p }?.count ?: 0) + noted, noted)
        }
    }.stateIn(viewModelScope, whileVisible, emptyMap())

    val lastRead = store.lastRead.stateIn(viewModelScope, whileVisible, null)

    val showTranslation = store.showTranslation.stateIn(viewModelScope, whileVisible, true)

    fun setShowTranslation(show: Boolean) = viewModelScope.launch { store.setShowTranslation(show) }

    val lessonsDone = store.lessonsDone.stateIn(viewModelScope, whileVisible, emptySet())

    fun finishLesson(id: String) = viewModelScope.launch {
        store.addLesson(id)
        day.value?.let { weeks.setLearned(Learned(it.toEpochDay(), Progress.LESSON, id, 1)) }
        stepDone(Act.LEARN_LESSON)
    }

    /** Avancer dans une leçon ou une sourate coche l'étape du jour. */
    private fun stepDone(act: Act) { day.value?.let { setAct(it, act, true) } }

    /** Étapes du chemin faites, par jour, sur les sept derniers jours. */
    val pathWeek = day.filterNotNull()
        .flatMapLatest { journal.actsSince(it.toEpochDay() - 6, Reminders.path) }
        .map { list -> list.groupingBy { it.epochDay }.eachCount() }
        .stateIn(viewModelScope, whileVisible, emptyMap())

    val namesKnown = store.namesKnown.stateIn(viewModelScope, whileVisible, emptySet())

    fun setNameKnown(name: String, known: Boolean) = viewModelScope.launch {
        store.setNameKnown(name, known)
        if (known) day.value?.let { weeks.setLearned(Learned(it.toEpochDay(), Progress.NAME, name, 1)) } else weeks.unlearn(Progress.NAME, name)
    }

    /** Les jardins, null tant qu'ils ne sont pas lus. */
    val gardens = gardenFlow(journal, weeks, fasts).stateIn(viewModelScope, whileVisible, null)

    /** Un zikr mené à son terme : une fleur par zikr et par jour. */
    fun zikrDone(id: String) = viewModelScope.launch { day.value?.let { weeks.setLearned(Learned(it.toEpochDay(), Progress.ZIKR, id, 1)) } }

    /** Un acte proposé par « Comment allez-vous ? ». On note qu'un bien a été fait, jamais ce que la personne ressentait. */
    fun deedDone() = viewModelScope.launch { day.value?.let { weeks.addLearned(it.toEpochDay(), Progress.DEED, "acte") } }

    private suspend fun oldDebt(kind: Progress, item: String) { day.value?.let { weeks.addLearned(it.toEpochDay(), kind, item) } }

    val fastLogs = fasts.logs().map { list -> list.associate { it.epochDay to it.status } }
        .stateIn(viewModelScope, whileVisible, emptyMap())

    val fastsToMakeUp = combine(fasts.backlog(), fasts.logs()) { old, logs ->
        val noted = logs.count { it.status == FastStatus.TO_MAKE_UP }
        Remaining((old ?: 0) + noted, noted)
    }.stateIn(viewModelScope, whileVisible, Remaining(0, 0))

    fun setFast(date: LocalDate, status: FastStatus?) = viewModelScope.launch {
        if (status == null) fasts.clearLog(date.toEpochDay()) else fasts.setLog(FastLog(date.toEpochDay(), status))
    }

    fun makeUpFast() = viewModelScope.launch { if (fasts.makeUpOne()) oldDebt(Progress.OLD_FAST, "jeûne") }

    fun setFastsToMakeUp(total: Int) = viewModelScope.launch { fasts.setRemaining(total) }

    val memos = memoTable.all().map { rows ->
        rows.associate { it.surah to it.toMemo() }
    }.stateIn(viewModelScope, whileVisible, emptyMap())

    fun saveMemo(m: Memo) = viewModelScope.launch {
        weeks.saveMemo(MemoRow(m.surah, m.verses, m.level, m.review?.toEpochDay()), (day.value ?: LocalDate.now()).toEpochDay())
        stepDone(Act.LEARN_SURAH)
    }

    fun removeMemo(surah: Int) = viewModelScope.launch { weeks.forgetMemo(surah) }

    /** Invocations apprises, par texte. */
    val textMemos = memoTable.texts().map { rows ->
        rows.associate { it.text to it.toMemo() }
    }.stateIn(viewModelScope, whileVisible, emptyMap())

    fun saveTextMemo(text: String, m: Memo) = viewModelScope.launch {
        val before = textMemos.value[text]
        memoTable.saveText(TextMemoRow(text, m.verses, m.level, m.review?.toEpochDay()))
        // Un nouveau morceau su, ou une révision.
        if (m != before) day.value?.let { weeks.addLearned(it.toEpochDay(), Progress.INVOCATION, text) }
    }

    fun removeTextMemo(text: String) = viewModelScope.launch {
        memoTable.forgetText(text)
        weeks.unlearn(Progress.INVOCATION, text)
    }

    fun week(start: LocalDate) = weeks.week(start)

    /** Semaine en cours, pour l'objectif affiché à l'accueil. */
    val currentWeek = day.filterNotNull().flatMapLatest { weeks.week(weekOf(it)) }.stateIn(viewModelScope, whileVisible, WeekStats())

    fun setGoal(week: LocalDate, goal: Goal?) = viewModelScope.launch {
        if (goal == null) weeks.removeGoal(week.toEpochDay()) else weeks.setGoal(WeekGoal(week.toEpochDay(), goal.kind, goal.target))
    }

    val readingPlan = store.readingPlan.stateIn(viewModelScope, whileVisible, null)

    fun setReadingPlan(plan: ReadingPlan?) = viewModelScope.launch { store.setReadingPlan(plan) }

    fun setLastRead(surah: Int, verse: Int) = viewModelScope.launch { store.setLastRead(surah, verse) }

    /** Acte ou verset demandé par une notification ou le widget, jusqu'à ce que l'écran l'ouvre. */
    val requested = MutableStateFlow<Request?>(null)

    fun open(act: Act) { requested.value = Request(act = act) }

    fun open(verse: VersePlace) { requested.value = Request(verse = verse) }

    fun showDay(date: LocalDate) { day.value = date }

    private val usageStore = app.rafiq.usage

    /** null tant que la réponse n'est pas lue, pour ne pas reposer la question. */
    val usage = usageStore.usage.stateIn(viewModelScope, whileVisible, null as Usage?)

    fun setConsent(yes: Boolean) = viewModelScope.launch { usageStore.setConsent(yes) }

    fun noteUsage(date: LocalDate, part: Part?) = viewModelScope.launch { usageStore.note(date, part) }

    fun planQuestion(date: LocalDate) = viewModelScope.launch { usageStore.planQuestion(date) }

    fun nextQuestion(date: LocalDate) = viewModelScope.launch { usageStore.nextQuestion(date) }

    fun updateSettings(change: (Settings) -> Settings) = viewModelScope.launch {
        store.update(change)
        reschedule()
    }

    suspend fun reschedule() = PrayerScheduler.schedule(getApplication(), store.current())

    fun setStatus(date: LocalDate, prayer: Prayer, status: PrayerStatus?) = viewModelScope.launch {
        if (status == null) journal.clearLog(date.toEpochDay(), prayer)
        else journal.setLog(PrayerLog(date.toEpochDay(), prayer, status))
    }

    fun setAct(date: LocalDate, act: Act, done: Boolean) = if (act == Act.FAST_RAMADAN) setFast(date, FastStatus.FASTED.takeIf { done }) else viewModelScope.launch {
        if (done) Notifications.cancelReminder(getApplication(), act)
        if (done) journal.addAct(ActDone(date.toEpochDay(), act)) else journal.removeAct(date.toEpochDay(), act)
    }

    fun makeUpOne(prayer: Prayer) = viewModelScope.launch { if (journal.makeUpOne(prayer)) oldDebt(Progress.OLD_PRAYER, prayer.name) }

    fun setRemaining(prayer: Prayer, total: Int) = viewModelScope.launch { journal.setRemaining(prayer, total) }
}
