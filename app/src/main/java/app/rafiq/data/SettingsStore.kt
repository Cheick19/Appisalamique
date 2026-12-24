package app.rafiq.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.rafiq.domain.Place
import app.rafiq.domain.Act
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
import app.rafiq.domain.ReminderTime
import app.rafiq.domain.Reminders
import app.rafiq.domain.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.ZoneId

internal val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    val settings: Flow<Settings> = context.dataStore.data.map(::read)

    suspend fun current(): Settings = settings.first()

    suspend fun update(change: (Settings) -> Settings) {
        context.dataStore.edit { write(it, change(read(it))) }
    }

    val showTranslation: Flow<Boolean> = context.dataStore.data.map { it[TRANSLATION] ?: true }

    suspend fun setShowTranslation(show: Boolean) { context.dataStore.edit { it[TRANSLATION] = show } }

    /** Leçons du parcours déjà suivies. */
    val lessonsDone: Flow<Set<String>> = context.dataStore.data.map { it[LESSONS].orEmpty() }

    suspend fun addLesson(id: String) { context.dataStore.edit { it[LESSONS] = it[LESSONS].orEmpty() + id } }

    /** Noms d'Allah marqués comme connus. */
    val namesKnown: Flow<Set<String>> = context.dataStore.data.map { it[NAMES].orEmpty() }

    suspend fun setNameKnown(name: String, known: Boolean) {
        context.dataStore.edit { it[NAMES] = if (known) it[NAMES].orEmpty() + name else it[NAMES].orEmpty() - name }
    }

    /** Plan de lecture du Coran, null si aucun n'est commencé. */
    val readingPlan: Flow<ReadingPlan?> = context.dataStore.data.map { p -> p[PLAN_PARTS]?.let { ReadingPlan(it, p[PLAN_DONE] ?: 0) } }

    suspend fun setReadingPlan(plan: ReadingPlan?) {
        context.dataStore.edit {
            if (plan == null) { it.remove(PLAN_PARTS); it.remove(PLAN_DONE) } else { it[PLAN_PARTS] = plan.parts; it[PLAN_DONE] = plan.done }
        }
    }

    /** Dernière lecture du Coran : sourate et verset. */
    val lastRead: Flow<Pair<Int, Int>?> = context.dataStore.data.map { p -> p[READ_SURAH]?.let { it to (p[READ_VERSE] ?: 1) } }

    suspend fun setLastRead(surah: Int, verse: Int) {
        context.dataStore.edit { it[READ_SURAH] = surah; it[READ_VERSE] = verse }
    }

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            onboarded = p[ONBOARDED] ?: false,
            profile = enumOr(p[PROFILE], d.profile),
            school = enumOr(p[SCHOOL], d.school),
            method = enumOr(p[METHOD], d.method),
            highLatitude = enumOr(p[HIGH_LAT], d.highLatitude),
            place = readPlace(p) ?: d.place,
            adjustments = Prayer.entries.associateWith { p[adjustKey(it)] ?: 0 },
            hijriOffset = p[HIJRI] ?: 0,
            notifications = Prayer.entries.associateWith {
                val mode = enumOr(p[notifyKey(it)], d.notification(it))
                // Avant la version 0.19, l'application n'avait pas d'adhan : « son court » était le réglage de départ, pas un choix.
                if (mode == NotificationMode.SOUND && p[ADHAN_INCLUDED] != true) NotificationMode.ADHAN else mode
            },
            adhanUri = p[ADHAN],
            reminders = Reminders.acts.mapNotNull { act ->
                p[remindKey(act)]?.let { name -> act to ReminderTime.entries.firstOrNull { it.name == name && it.act == act } }
            }.toMap(),
        )
    }

    private fun readPlace(p: Preferences): Place? {
        val zone = runCatching { ZoneId.of(p[ZONE]) }.getOrNull() ?: return null
        return Place(p[PLACE] ?: return null, p[COUNTRY] ?: "", p[LAT] ?: return null, p[LON] ?: return null, zone)
    }

    private fun write(p: MutablePreferences, s: Settings) {
        p[ONBOARDED] = s.onboarded
        p[ADHAN_INCLUDED] = true
        p[PROFILE] = s.profile.name
        p[SCHOOL] = s.school.name
        p[METHOD] = s.method.name
        p[HIGH_LAT] = s.highLatitude.name
        p[PLACE] = s.place.name
        p[COUNTRY] = s.place.country
        p[LAT] = s.place.latitude
        p[LON] = s.place.longitude
        p[ZONE] = s.place.zone.id
        p[HIJRI] = s.hijriOffset
        Prayer.entries.forEach {
            p[adjustKey(it)] = s.adjustment(it)
            p[notifyKey(it)] = s.notification(it).name
        }
        Reminders.acts.forEach { act ->
            // Sans choix enregistré, le profil continue de décider.
            if (act in s.reminders) p[remindKey(act)] = s.reminders[act]?.name ?: "OFF" else p.remove(remindKey(act))
        }
        if (s.adhanUri == null) p.remove(ADHAN) else p[ADHAN] = s.adhanUri
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private companion object {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val PROFILE = stringPreferencesKey("profile")
        val SCHOOL = stringPreferencesKey("school")
        val METHOD = stringPreferencesKey("method")
        val HIGH_LAT = stringPreferencesKey("high_latitude")
        val PLACE = stringPreferencesKey("place")
        val COUNTRY = stringPreferencesKey("country")
        val LAT = doublePreferencesKey("lat")
        val LON = doublePreferencesKey("lon")
        val ZONE = stringPreferencesKey("zone")
        val HIJRI = intPreferencesKey("hijri_offset")
        val TRANSLATION = booleanPreferencesKey("quran_translation")
        val LESSONS = stringSetPreferencesKey("lessons_done")
        val NAMES = stringSetPreferencesKey("names_known")
        val PLAN_PARTS = intPreferencesKey("plan_parts")
        val PLAN_DONE = intPreferencesKey("plan_done")
        val READ_SURAH = intPreferencesKey("read_surah")
        val READ_VERSE = intPreferencesKey("read_verse")
        val ADHAN = stringPreferencesKey("adhan_uri")
        val ADHAN_INCLUDED = booleanPreferencesKey("adhan_included")
        fun adjustKey(p: Prayer) = intPreferencesKey("adjust_${p.name}")
        fun remindKey(a: Act) = stringPreferencesKey("remind_${a.name}")
        fun notifyKey(p: Prayer) = stringPreferencesKey("notify_${p.name}")
    }
}
