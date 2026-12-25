package app.rafiq.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.rafiq.R
import app.rafiq.data.GardenVisit
import app.rafiq.data.totals
import app.rafiq.domain.Garden
import app.rafiq.domain.Grove
import app.rafiq.domain.Hijri
import app.rafiq.domain.Prayer
import app.rafiq.domain.PrayerCalculator
import app.rafiq.domain.Settings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

private val Grove.title: Int
    @StringRes get() = when (this) {
        Grove.TREES -> R.string.grove_trees
        Grove.FLOWERS -> R.string.grove_flowers
        Grove.RIVER -> R.string.grove_river
        Grove.LIGHTS -> R.string.grove_lights
        Grove.WORKS -> R.string.grove_works
        Grove.PALMS -> R.string.grove_palms
    }

private val Grove.from: Int
    @StringRes get() = when (this) {
        Grove.TREES -> R.string.grove_trees_d
        Grove.FLOWERS -> R.string.grove_flowers_d
        Grove.RIVER -> R.string.grove_river_d
        Grove.LIGHTS -> R.string.grove_lights_d
        Grove.WORKS -> R.string.grove_works_d
        Grove.PALMS -> R.string.grove_palms_d
    }

private val Grove.count: Int
    @PluralsRes get() = when (this) {
        Grove.TREES -> R.plurals.grove_trees_n
        Grove.FLOWERS -> R.plurals.grove_flowers_n
        Grove.RIVER -> R.plurals.grove_river_n
        Grove.LIGHTS -> R.plurals.grove_lights_n
        Grove.WORKS -> R.plurals.grove_works_n
        Grove.PALMS -> R.plurals.grove_palms_n
    }

/** Le ciel du jardin suit l'heure de l'endroit où l'on prie. */
fun gardenSky(now: Instant, settings: Settings): GardenSky {
    val times = PrayerCalculator.day(now.atZone(settings.place.zone).toLocalDate(), settings) ?: return GardenSky.DAY
    val sunset = times.prayers.getValue(Prayer.MAGHRIB)
    return when {
        now < times.prayers.getValue(Prayer.FAJR) || now >= times.prayers.getValue(Prayer.ISHA) -> GardenSky.NIGHT
        now < times.sunrise.plus(Duration.ofMinutes(40)) -> GardenSky.DAWN
        now < sunset.minus(Duration.ofMinutes(50)) -> GardenSky.DAY
        else -> GardenSky.SUNSET
    }
}

private fun isRamadan(now: Instant, settings: Settings) =
    Hijri.of(now.atZone(settings.place.zone).toLocalDate(), settings.hijriOffset).isRamadan

/** Carte de l'accueil : le jardin tel qu'il est, vu de près. */
@Composable
fun GardenCard(gardens: List<Garden>, now: Instant, settings: Settings, onOpen: () -> Unit) {
    val grain = remember { paperGrain() }
    val garden = gardens.last()
    val sky = remember(now, settings) { gardenSky(now, settings) }
    val festive = isRamadan(now, settings)
    Surface(onOpen, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column {
            Canvas(Modifier.fillMaxWidth().height(150.dp).clipToBounds()) {
                val rest = size.width / GARDEN_RATIO - size.height
                inset(0f, -rest * .5f, 0f, -rest * .5f) { garden(gardens.lastIndex, garden::grown, sky, festive, grain) }
            }
            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.garden), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (garden.isEmpty) R.string.garden_card_empty else R.string.garden_card),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
    }
}

/** [onGrow] ouvre ce qui fait pousser une partie du jardin. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GardenScreen(gardens: List<Garden>, now: Instant, day: LocalDate, settings: Settings, onGrow: (Grove) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val visit = remember { GardenVisit(context) }
    val totals = remember(gardens) { gardens.totals() }
    // Gardés tels qu'ils étaient à l'ouverture, même si l'écran tourne.
    val seen = rememberSaveable { ArrayList(visit.seen().values) }
    val lastDay = rememberSaveable { visit.day ?: -1 }
    LaunchedEffect(totals) { visit.save(totals, day.toEpochDay()) }
    val news = Grove.entries.associateWith { (totals.getValue(it) - seen[it.ordinal]).coerceAtLeast(0) }

    var shown by rememberSaveable(gardens.size) { mutableIntStateOf(gardens.lastIndex) }
    val garden = gardens[shown]
    val latest = shown == gardens.lastIndex
    // Ce qui est nouveau pousse sous les yeux.
    val growth = remember { Animatable(0f) }
    LaunchedEffect(Unit) { growth.animateTo(1f, tween(2600, delayMillis = 350)) }
    fun grown(grove: Grove): Float {
        val now = garden.counts[grove] ?: 0
        val before = if (latest) (now - news.getValue(grove)).coerceAtLeast(0) else now
        return Garden.grown(grove, before + (now - before) * growth.value)
    }
    val grain = remember { paperGrain() }
    val sky = remember(now, settings) { gardenSky(now, settings) }
    val festive = isRamadan(now, settings)

    Scaffold(topBar = {
        TopAppBar({ Text(stringResource(R.string.garden)) }, navigationIcon = {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        })
    }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val description = Grove.entries.filter { (garden.counts[it] ?: 0) > 0 }.map { stringResource(it.title) }.joinToString(", ")
                .let { if (it.isEmpty()) stringResource(R.string.garden_bare) else stringResource(R.string.garden_see, it) }
            Canvas(Modifier.fillMaxWidth().aspectRatio(GARDEN_RATIO).clip(RoundedCornerShape(28.dp)).semantics { contentDescription = description }) {
                garden(shown, ::grown, sky, festive, grain)
            }
            if (gardens.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ shown-- }, enabled = shown > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.garden_previous)) }
                Text(
                    stringResource(R.string.garden_rank, shown + 1, gardens.size), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                )
                IconButton({ shown++ }, enabled = !latest) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.garden_next)) }
            }

            val grownNow = news.filterValues { it > 0 }
            Text(
                when {
                    totals.values.all { it == 0 } -> stringResource(R.string.garden_first)
                    lastDay < 0 -> stringResource(R.string.garden_already)
                    grownNow.isNotEmpty() -> stringResource(R.string.garden_news, grownNow.map { (g, n) -> pluralStringResource(g.count, n, n) }.joinToString(", "))
                    day.toEpochDay() - lastDay >= 3 -> stringResource(R.string.garden_waited)
                    else -> stringResource(R.string.garden_same)
                },
                Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge,
            )

            SectionTitle(stringResource(R.string.garden_legend), Modifier.padding(start = 4.dp, top = 6.dp))
            Panel {
                Grove.entries.forEach { grove ->
                    val n = garden.counts[grove] ?: 0
                    Row(
                        Modifier.fillMaxWidth().clickable { onGrow(grove) }.heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(grove.title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(grove.from), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (n > 0) Text(pluralStringResource(grove.count, n, n), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Small(stringResource(R.string.garden_rule), Modifier.padding(horizontal = 4.dp))
            Notice(stringResource(R.string.garden_note))
        }
    }
}
