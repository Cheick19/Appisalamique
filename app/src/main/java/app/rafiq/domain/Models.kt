package app.rafiq.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }

/** Seule l'école hanafite change le calcul du Asr ; les autres partagent la même règle. */
enum class School { MALIKI, SHAFII, HANBALI, HANAFI }

enum class Profile { NEW_MUSLIM, RETURNING, REGULAR, PARENT }

enum class NotificationMode { OFF, SILENT, SOUND, ADHAN }

enum class HighLatitude { MIDDLE_OF_NIGHT, SEVENTH_OF_NIGHT, TWILIGHT_ANGLE }

/** Angles du soleil sous l'horizon. [ishaMinutes] remplace l'angle du Isha quand il est défini. */
enum class Method(val fajrAngle: Double, val ishaAngle: Double, val ishaMinutes: Int = 0) {
    MUSLIM_WORLD_LEAGUE(18.0, 17.0),
    FRANCE_12(12.0, 12.0),
    MOROCCO(19.0, 17.0),
    ALGERIA(18.0, 17.0),
    TUNISIA(18.0, 18.0),
    EGYPT(19.5, 17.5),
    UMM_AL_QURA(18.5, 0.0, 90),
    KARACHI(18.0, 18.0),
    NORTH_AMERICA(15.0, 15.0);

    companion object {
        /** Point de départ raisonnable ; l'utilisateur doit comparer avec sa mosquée. */
        fun forCountry(code: String?): Method = when (code) {
            "FR" -> FRANCE_12
            "MA" -> MOROCCO
            "DZ" -> ALGERIA
            "TN" -> TUNISIA
            "EG" -> EGYPT
            "SA" -> UMM_AL_QURA
            "PK" -> KARACHI
            "US", "CA" -> NORTH_AMERICA
            else -> MUSLIM_WORLD_LEAGUE
        }
    }
}

data class Place(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val zone: ZoneId,
)

data class Settings(
    val onboarded: Boolean = false,
    val profile: Profile = Profile.RETURNING,
    val school: School = School.MALIKI,
    val method: Method = Method.MUSLIM_WORLD_LEAGUE,
    val highLatitude: HighLatitude = HighLatitude.MIDDLE_OF_NIGHT,
    val place: Place = Cities.default,
    val adjustments: Map<Prayer, Int> = emptyMap(),
    val hijriOffset: Int = 0,
    val notifications: Map<Prayer, NotificationMode> = emptyMap(),
    /** Fichier choisi sur le téléphone ; null : l'adhan fourni avec l'application. */
    val adhanUri: String? = null,
    val reminders: Map<Act, ReminderTime?> = emptyMap(),
) {
    /** null quand le rappel est désactivé ; sans choix de l'utilisateur, le profil décide. */
    fun reminder(act: Act): ReminderTime? =
        if (act in reminders) reminders[act] else Reminders.default(act, profile)

    fun adjustment(p: Prayer) = adjustments[p] ?: 0
    fun notification(p: Prayer) = notifications[p] ?: NotificationMode.ADHAN
}

data class PrayerSlot(val prayer: Prayer, val date: LocalDate, val time: Instant)

data class DayTimes(
    val date: LocalDate,
    val sunrise: Instant,
    val prayers: Map<Prayer, Instant>,
) {
    val slots get() = Prayer.entries.map { PrayerSlot(it, date, prayers.getValue(it)) }
}
