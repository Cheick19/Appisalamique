package app.rafiq.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.domain.Cities
import app.rafiq.domain.Method
import app.rafiq.domain.Place
import app.rafiq.domain.Profile
import app.rafiq.domain.School
import app.rafiq.domain.Settings

@Composable
fun OnboardingScreen(onDone: (Settings) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var profile by rememberSaveable { mutableStateOf(Profile.RETURNING) }
    var school by rememberSaveable { mutableStateOf(School.MALIKI) }
    var place by remember { mutableStateOf<Place?>(null) }
    BackHandler(step > 0) { step-- }

    // Le lieu n'est pas conservé si le système ferme l'application : on le redemande.
    if (step == 3 && place == null) step = 2
    fun finish() {
        val chosen = place ?: Cities.default
        onDone(Settings(profile = profile, school = school, place = chosen, method = Method.forCountry(chosen.country)))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp)) {
        when (step) {
            0 -> Choices(
                stringResource(R.string.welcome_title), stringResource(R.string.welcome_body), stringResource(R.string.ask_profile),
                Profile.entries, profile, { it.labels }, { profile = it }, Modifier.weight(1f),
            )
            1 -> Choices(
                stringResource(R.string.ask_school), stringResource(R.string.ask_school_d), null,
                School.entries, school, { it.labels }, { school = it }, Modifier.weight(1f),
            )
            2 -> {
                Header(stringResource(R.string.ask_place), stringResource(R.string.ask_place_d))
                PlacePicker(place, { place = it; step = 3 }, Modifier.weight(1f).padding(top = 20.dp))
            }
            else -> {
                Header(stringResource(R.string.ask_notifications), stringResource(R.string.ask_notifications_d))
                Spacer(Modifier.weight(1f))
                Button({
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else finish()
                }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.allow_notifications)) }
                TextButton(::finish, Modifier.fillMaxWidth()) { Text(stringResource(R.string.later)) }
            }
        }
        if (step < 2) Button({ step++ }, Modifier.fillMaxWidth().padding(top = 12.dp)) { Text(stringResource(R.string.next)) }
    }
}

@Composable
private fun Header(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
    Text(
        body, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun <T> Choices(
    title: String, body: String, question: String?, options: List<T>, selected: T,
    labels: (T) -> Pair<Int, Int>, onPick: (T) -> Unit, modifier: Modifier,
) = Column(modifier.verticalScroll(rememberScrollState())) {
    Header(title, body)
    if (question != null) SectionTitle(question, Modifier.padding(top = 28.dp))
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            val (label, detail) = labels(option)
            val on = option == selected
            Surface(
                selected = on, onClick = { onPick(option) }, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                border = if (on) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(detail), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
