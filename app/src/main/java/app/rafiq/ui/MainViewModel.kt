package app.rafiq.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.rafiq.alarm.Notifications
import app.rafiq.alarm.PrayerScheduler
import app.rafiq.data.ActDone
import app.rafiq.data.PrayerLog
import app.rafiq.data.PrayerStatus
import app.rafiq.domain.Act
import app.rafiq.domain.Prayer
import app.rafiq.domain.Settings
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

data class Remaining(val total: Int, val fromJournal: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = app.rafiq.settings
    private val journal = app.rafiq.journal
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

    fun finishLesson(id: String) = viewModelScope.launch { store.addLesson(id) }

    val namesKnown = store.namesKnown.stateIn(viewModelScope, whileVisible, emptySet())

    fun setNameKnown(name: String, known: Boolean) = viewModelScope.launch { store.setNameKnown(name, known) }

    fun setLastRead(surah: Int, verse: Int) = viewModelScope.launch { store.setLastRead(surah, verse) }

    /** Série demandée par une notification, jusqu'à ce que l'écran l'ouvre. */
    val requested = MutableStateFlow<Act?>(null)

    fun open(act: Act) { requested.value = act }

    fun showDay(date: LocalDate) { day.value = date }

    fun updateSettings(change: (Settings) -> Settings) = viewModelScope.launch {
        store.update(change)
        reschedule()
    }

    suspend fun reschedule() = PrayerScheduler.schedule(getApplication(), store.current())

    fun setStatus(date: LocalDate, prayer: Prayer, status: PrayerStatus?) = viewModelScope.launch {
        if (status == null) journal.clearLog(date.toEpochDay(), prayer)
        else journal.setLog(PrayerLog(date.toEpochDay(), prayer, status))
    }

    fun setAct(date: LocalDate, act: Act, done: Boolean) = viewModelScope.launch {
        if (done) Notifications.cancelReminder(getApplication(), act)
        if (done) journal.addAct(ActDone(date.toEpochDay(), act)) else journal.removeAct(date.toEpochDay(), act)
    }

    fun makeUpOne(prayer: Prayer) = viewModelScope.launch { journal.makeUpOne(prayer) }

    fun setRemaining(prayer: Prayer, total: Int) = viewModelScope.launch { journal.setRemaining(prayer, total) }
}
