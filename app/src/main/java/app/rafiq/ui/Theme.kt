package app.rafiq.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val light = lightColorScheme(
    primary = Color(0xFF2B3A86), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE2FA), onPrimaryContainer = Color(0xFF141B3C),
    secondary = Color(0xFF8A5A00), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE2FA), onSecondaryContainer = Color(0xFF141B3C),
    tertiary = Color(0xFF8A5A00),
    background = Color(0xFFF4F5FA), onBackground = Color(0xFF171B2E),
    surface = Color(0xFFF4F5FA), onSurface = Color(0xFF171B2E),
    onSurfaceVariant = Color(0xFF555B75), outlineVariant = Color(0xFFDCDFEC),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE8EAF4),
)
private val dark = darkColorScheme(
    primary = Color(0xFFB3C0FF), onPrimary = Color(0xFF141B3C),
    primaryContainer = Color(0xFF2B3670), onPrimaryContainer = Color(0xFFDDE2FA),
    secondary = Color(0xFFF2B33D), onSecondary = Color(0xFF2A1B00),
    secondaryContainer = Color(0xFF2B3670), onSecondaryContainer = Color(0xFFDDE2FA),
    tertiary = Color(0xFFF2B33D),
    background = Color(0xFF0E1226), onBackground = Color(0xFFE7E9F5),
    surface = Color(0xFF0E1226), onSurface = Color(0xFFE7E9F5),
    onSurfaceVariant = Color(0xFFA9AFCB), outlineVariant = Color(0xFF2A304E),
    surfaceContainerLowest = Color(0xFF0E1226), surfaceContainerLow = Color(0xFF181D38),
    surfaceContainer = Color(0xFF181D38), surfaceContainerHigh = Color(0xFF1D2342), surfaceContainerHighest = Color(0xFF272E52),
)

val Saffron = Color(0xFFF2B33D)

@Composable
fun RafiqTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) dark else light,
        typography = base.copy(
            // Chiffres à largeur fixe : les horaires restent alignés.
            displayLarge = base.displayLarge.copy(fontSize = 60.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            bodyLarge = base.bodyLarge.copy(fontFeatureSettings = "tnum"),
        ),
        content = content,
    )
}
