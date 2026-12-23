package app.rafiq.ui

import android.content.res.Resources
import androidx.annotation.StringRes
import app.rafiq.R
import app.rafiq.data.FastStatus
import app.rafiq.data.PrayerStatus
import app.rafiq.domain.Act
import app.rafiq.domain.HighLatitude
import app.rafiq.domain.Hijri
import app.rafiq.domain.Method
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
import app.rafiq.domain.Profile
import app.rafiq.domain.School
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// L'interface n'existe qu'en français pour l'instant ; les dates doivent suivre la même langue.
private val locale = Locale.FRENCH
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", locale)
private val dateFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", locale)

fun formatTime(t: Instant, zone: ZoneId): String = timeFormat.format(t.atZone(zone))
fun formatDate(d: LocalDate): String = dateFormat.format(d)
private val shortFormat = DateTimeFormatter.ofPattern("EEE d MMM", locale)
fun formatShortDate(d: LocalDate): String = shortFormat.format(d)
fun formatDuration(d: Duration): String {
    val minutes = (d.seconds + 59) / 60
    val h = minutes / 60
    val m = minutes % 60
    return if (h == 0L) "$m min" else if (m == 0L) "$h h" else "$h h ${m.toString().padStart(2, '0')}"
}

fun Hijri.format(r: Resources) = "$day ${r.getStringArray(R.array.hijri_months)[month - 1]} $year"

@StringRes
fun Prayer.label(date: LocalDate? = null): Int = when (this) {
    Prayer.FAJR -> R.string.fajr
    Prayer.DHUHR -> if (date?.dayOfWeek == DayOfWeek.FRIDAY) R.string.jumua else R.string.dhuhr
    Prayer.ASR -> R.string.asr
    Prayer.MAGHRIB -> R.string.maghrib
    Prayer.ISHA -> R.string.isha
}

@get:StringRes
val PrayerStatus.label get() = when (this) {
    PrayerStatus.ON_TIME -> R.string.status_on_time
    PrayerStatus.CONGREGATION -> R.string.status_congregation
    PrayerStatus.LATE -> R.string.status_late
    PrayerStatus.MISSED -> R.string.status_missed
    PrayerStatus.MADE_UP -> R.string.status_made_up
    PrayerStatus.EXCUSED -> R.string.status_excused
}

val Profile.labels get() = when (this) {
    Profile.NEW_MUSLIM -> R.string.profile_new to R.string.profile_new_d
    Profile.RETURNING -> R.string.profile_returning to R.string.profile_returning_d
    Profile.REGULAR -> R.string.profile_regular to R.string.profile_regular_d
    Profile.PARENT -> R.string.profile_parent to R.string.profile_parent_d
}

val School.labels get() = when (this) {
    School.MALIKI -> R.string.school_maliki to R.string.school_maliki_d
    School.SHAFII -> R.string.school_shafii to R.string.school_shafii_d
    School.HANBALI -> R.string.school_hanbali to R.string.school_hanbali_d
    School.HANAFI -> R.string.school_hanafi to R.string.school_hanafi_d
}

@get:StringRes
val Method.label get() = when (this) {
    Method.MUSLIM_WORLD_LEAGUE -> R.string.method_mwl
    Method.FRANCE_12 -> R.string.method_fr
    Method.MOROCCO -> R.string.method_ma
    Method.ALGERIA -> R.string.method_dz
    Method.TUNISIA -> R.string.method_tn
    Method.EGYPT -> R.string.method_eg
    Method.UMM_AL_QURA -> R.string.method_sa
    Method.KARACHI -> R.string.method_pk
    Method.NORTH_AMERICA -> R.string.method_na
}

@get:StringRes
val HighLatitude.label get() = when (this) {
    HighLatitude.MIDDLE_OF_NIGHT -> R.string.hl_middle
    HighLatitude.SEVENTH_OF_NIGHT -> R.string.hl_seventh
    HighLatitude.TWILIGHT_ANGLE -> R.string.hl_angle
}

@get:StringRes
val NotificationMode.label get() = when (this) {
    NotificationMode.OFF -> R.string.mode_off
    NotificationMode.SILENT -> R.string.mode_silent
    NotificationMode.SOUND -> R.string.mode_sound
    NotificationMode.ADHAN -> R.string.mode_adhan
}

@get:StringRes
val FastStatus.label get() = when (this) {
    FastStatus.FASTED -> R.string.fast_done
    FastStatus.TO_MAKE_UP -> R.string.fast_missed
    FastStatus.MADE_UP -> R.string.fast_made_up
    FastStatus.FED -> R.string.fast_fed
}

/** Le rappel du jeûne est en fait celui du souhour. */
@get:StringRes
val Act.reminderTitle get() = if (this == Act.FAST_RAMADAN) R.string.suhur_reminder else title
