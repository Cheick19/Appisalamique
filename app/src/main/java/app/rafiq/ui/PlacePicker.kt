package app.rafiq.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import app.rafiq.R
import app.rafiq.domain.Cities
import app.rafiq.domain.Place
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.resume

/** Position approximative, sans service Google : quelques kilomètres suffisent pour les horaires. */
@SuppressLint("MissingPermission")
private suspend fun locate(c: Context): Location? {
    val manager = c.getSystemService(LocationManager::class.java)
    for (provider in listOf(LocationManager.NETWORK_PROVIDER, "fused", LocationManager.GPS_PROVIDER)) {
        val found = runCatching {
            if (!manager.isProviderEnabled(provider)) return@runCatching null
            withTimeoutOrNull(15_000) {
                suspendCancellableCoroutine { next ->
                    val signal = CancellationSignal()
                    next.invokeOnCancellation { signal.cancel() }
                    LocationManagerCompat.getCurrentLocation(
                        manager, provider, signal, ContextCompat.getMainExecutor(c),
                    ) { if (next.isActive) next.resume(it) }
                }
            } ?: manager.getLastKnownLocation(provider)
        }.getOrNull()
        if (found != null) return found
    }
    return null
}

@Composable
fun PlacePicker(selected: Place?, onPick: (Place) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val cities = remember(query) { Cities.search(query) }
    val myLocation = stringResource(R.string.my_location)

    fun findMe() {
        locating = true
        failed = false
        scope.launch {
            val found = locate(context)
            locating = false
            if (found == null) failed = true
            // Le pays du système donne une première méthode de calcul ; elle reste modifiable.
            else onPick(Place(myLocation, Locale.getDefault().country, found.latitude, found.longitude, ZoneId.systemDefault()))
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) findMe() else failed = true
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            {
                val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
                if (ContextCompat.checkSelfPermission(context, coarse) == PackageManager.PERMISSION_GRANTED) findMe()
                else permission.launch(coarse)
            },
            Modifier.fillMaxWidth(), enabled = !locating,
        ) {
            Icon(Icons.Default.LocationOn, null, Modifier.padding(end = 8.dp))
            Text(stringResource(if (locating) R.string.locating else R.string.use_location))
        }
        if (failed) Text(stringResource(R.string.location_failed), color = MaterialTheme.colorScheme.tertiary)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.search_city)) },
            leadingIcon = { Icon(Icons.Default.Search, null) },
        )
        if (cities.isEmpty()) Text(stringResource(R.string.no_city))
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(cities, key = { it.name + it.country }) { city ->
                Text(
                    "${city.name}, ${Locale("", city.country).getDisplayCountry(Locale.FRENCH)}",
                    Modifier.fillMaxWidth().clickable { onPick(city) }.padding(vertical = 14.dp, horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (city == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
