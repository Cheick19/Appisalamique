package app.rafiq.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.rafiq.R
import app.rafiq.alarm.Notifications
import app.rafiq.alarm.PrayerScheduler
import app.rafiq.domain.Act
import app.rafiq.domain.HighLatitude
import app.rafiq.domain.Method
import app.rafiq.domain.NotificationMode
import app.rafiq.domain.Prayer
import app.rafiq.domain.Profile
import app.rafiq.domain.ReminderTime
import app.rafiq.domain.Reminders
import app.rafiq.domain.School
import app.rafiq.domain.Settings
import app.rafiq.widget.DayWidget
import java.util.Locale

private enum class Choice { PROFILE, SCHOOL, METHOD, HIGH_LATITUDE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, update: ((Settings) -> Settings) -> Unit, onUsage: () -> Unit, onFeedback: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var choice by remember { mutableStateOf<Choice?>(null) }
    var notifying by remember { mutableStateOf<Prayer?>(null) }
    var reminding by remember { mutableStateOf<Act?>(null) }
    var choosingAdhan by remember { mutableStateOf(false) }
    var pickingPlace by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(true) }
    var exact by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        exact = PrayerScheduler.canBeExact(context)
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        // Après deux refus, Android ne montre plus la demande : on ouvre les réglages du système.
        if (!granted) context.open(
            Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    val audio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val kept = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.isSuccess
            if (kept) update { it.copy(adhanUri = uri.toString()) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (pickingPlace) R.string.place else R.string.settings)) },
                navigationIcon = {
                    IconButton({ if (pickingPlace) pickingPlace = false else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        if (pickingPlace) {
            BackHandler { pickingPlace = false }
            PlacePicker(settings.place, { place ->
                update {
                    // On garde la méthode choisie tant que l'utilisateur reste dans le même pays.
                    val method = if (place.country == it.place.country) it.method else Method.forCountry(place.country)
                    it.copy(place = place, method = method)
                }
                pickingPlace = false
            }, Modifier.padding(padding).imePadding().padding(horizontal = 20.dp))
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Label(R.string.section_me)
            Panel {
                Item(R.string.profile, stringResource(settings.profile.labels.first)) { choice = Choice.PROFILE }
                Item(R.string.school, stringResource(settings.school.labels.first)) { choice = Choice.SCHOOL }
            }

            Label(R.string.section_times)
            Panel {
                Item(R.string.place, settings.place.name) { pickingPlace = true }
                Item(R.string.method, stringResource(settings.method.label)) { choice = Choice.METHOD }
                Item(R.string.high_latitude, stringResource(settings.highLatitude.label)) { choice = Choice.HIGH_LATITUDE }
                Stepper(stringResource(R.string.hijri_offset), settings.hijriOffset, -2..2) { v -> update { it.copy(hijriOffset = v) } }
            }

            if (AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true) Panel {
                Item(R.string.widget_add, stringResource(R.string.widget_add_d)) {
                    AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, DayWidget::class.java), null, null)
                }
            }

            Label(R.string.adjustments)
            Panel {
                Prayer.entries.forEach { p ->
                    Stepper(stringResource(p.label()), settings.adjustment(p), -30..30) { v ->
                        update { it.copy(adjustments = it.adjustments + (p to v)) }
                    }
                }
            }

            Label(R.string.section_notifications)
            if (!allowed) Panel {
                Item(R.string.notifications_blocked) {
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else context.open(
                        Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }
            }
            if (!exact) Panel {
                Item(R.string.exact_blocked) {
                    if (Build.VERSION.SDK_INT >= 31) context.open(
                        Intent(SystemSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                    )
                }
            }
            Panel {
                Prayer.entries.forEach { p ->
                    Item(p.label(), stringResource(settings.notification(p).label)) { notifying = p }
                }
                Item(
                    R.string.adhan_file,
                    stringResource(if (settings.adhanUri == null) R.string.adhan_included else R.string.adhan_mine),
                ) { choosingAdhan = true }
                Item(R.string.battery, stringResource(R.string.battery_d)) {
                    context.open(Intent(SystemSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
                Item(R.string.test_notification) {
                    Notifications.announce(
                        context, context.getString(R.string.app_name), context.getString(R.string.notif_test), NotificationMode.ADHAN, settings.adhanUri,
                    )
                }
            }
            Text(
                stringResource(R.string.adhan_note), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Label(R.string.path_title)
            Panel {
                (Reminders.path + Act.WEEK_REVIEW).forEach { act -> Item(act.reminderTitle, reminderLabel(settings.reminder(act))) { reminding = act } }
            }
            Text(
                stringResource(R.string.path_reminders_note), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Label(R.string.section_reminders)
            Panel {
                Reminders.worship.forEach { act -> Item(act.reminderTitle, reminderLabel(settings.reminder(act))) { reminding = act } }
            }
            Text(
                stringResource(R.string.reminders_note), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Label(R.string.section_improve)
            Panel {
                Item(R.string.usage, stringResource(R.string.usage_d), onUsage)
                Item(R.string.feedback, stringResource(R.string.feedback_d), onFeedback)
            }
            Text(
                stringResource(R.string.about), Modifier.padding(4.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val close = { choice = null }
    when (choice) {
        null -> Unit
        Choice.PROFILE -> ChoiceDialog(
            stringResource(R.string.profile), Profile.entries, settings.profile, { stringResource(it.labels.first) },
            { stringResource(it.labels.second) }, { v -> update { it.copy(profile = v) }; close() }, close,
        )
        Choice.SCHOOL -> ChoiceDialog(
            stringResource(R.string.school), School.entries, settings.school, { stringResource(it.labels.first) },
            { stringResource(it.labels.second) }, { v -> update { it.copy(school = v) }; close() }, close,
        )
        Choice.METHOD -> ChoiceDialog(
            stringResource(R.string.method), Method.entries, settings.method, { stringResource(it.label) },
            onPick = { v -> update { it.copy(method = v) }; close() }, onDismiss = close,
        )
        Choice.HIGH_LATITUDE -> ChoiceDialog(
            stringResource(R.string.high_latitude), HighLatitude.entries, settings.highLatitude, { stringResource(it.label) },
            onPick = { v -> update { it.copy(highLatitude = v) }; close() }, onDismiss = close,
        )
    }
    reminding?.let { act ->
        ChoiceDialog(
            stringResource(act.reminderTitle), listOf(null) + ReminderTime.entries.filter { it.act == act }, settings.reminder(act),
            { reminderLabel(it) },
            onPick = { v -> update { it.copy(reminders = it.reminders + (act to v)) }; reminding = null },
            onDismiss = { reminding = null },
        )
    }
    if (choosingAdhan) ChoiceDialog(
        stringResource(R.string.adhan_file), listOf(false, true), settings.adhanUri != null,
        { stringResource(if (it) R.string.adhan_mine else R.string.adhan_included) },
        { stringResource(if (it) R.string.adhan_mine_d else R.string.adhan_included_d) },
        { mine ->
            choosingAdhan = false
            if (mine) audio.launch(arrayOf("audio/*")) else update { it.copy(adhanUri = null) }
        },
        { choosingAdhan = false },
    )
    notifying?.let { p ->
        ChoiceDialog(
            stringResource(p.label()), NotificationMode.entries, settings.notification(p), { stringResource(it.label) },
            { if (it == NotificationMode.ADHAN) stringResource(R.string.mode_adhan_d) else null },
            { v ->
                update { it.copy(notifications = it.notifications + (p to v)) }
                notifying = null
            },
            { notifying = null },
        )
    }
}

@Composable
private fun reminderLabel(time: ReminderTime?): String = when {
    time == null -> stringResource(R.string.reminder_off)
    time.prayer == null -> "%02d:%02d".format(Locale.ROOT, time.minutes / 60, time.minutes % 60)
    time.minutes < 0 -> stringResource(R.string.reminder_before, -time.minutes, stringResource(time.prayer.label()))
    else -> stringResource(R.string.reminder_after, time.minutes, stringResource(time.prayer.label()))
}

private fun Context.open(intent: Intent) {
    try { startActivity(intent) } catch (_: ActivityNotFoundException) {
        startActivity(Intent(SystemSettings.ACTION_SETTINGS)) // certains fabricants retirent des écrans
    }
}

@Composable
private fun Label(text: Int) = SectionTitle(stringResource(text), Modifier.padding(start = 4.dp, top = 12.dp))

@Composable
private fun Item(title: Int, value: String? = null, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.Center,
) {
    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
    if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Stepper(title: String, value: Int, range: IntRange, onChange: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 18.dp, end = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val minus = "${stringResource(R.string.minus)} $title"
    val plus = "${stringResource(R.string.plus)} $title"
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    IconButton({ onChange(value - 1) }, Modifier.semantics { contentDescription = minus }, enabled = value > range.first) {
        Text("−", style = MaterialTheme.typography.titleLarge)
    }
    Text(if (value > 0) "+$value" else "$value", Modifier.widthIn(min = 36.dp), textAlign = TextAlign.Center)
    IconButton({ onChange(value + 1) }, Modifier.semantics { contentDescription = plus }, enabled = value < range.last) {
        Text("+", style = MaterialTheme.typography.titleLarge)
    }
}
