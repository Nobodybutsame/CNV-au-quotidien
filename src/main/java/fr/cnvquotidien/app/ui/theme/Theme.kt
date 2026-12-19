package fr.cnvquotidien.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

// Palette : vert-bleu d'eau calme, bleu de crépuscule, fond brume.
private val Lac = Color(0xFF2E6F6A)
private val LacClair = Color(0xFF8FCBC4)
private val Crepuscule = Color(0xFF5B6C9D)
private val CrepusculeClair = Color(0xFFB9CCE8)
private val Brume = Color(0xFFD3DFDB)
private val Encre = Color(0xFF1B2A2B)
private val NuitLac = Color(0xFF101819)

private val Clair: ColorScheme = lightColorScheme(
    primary = Lac,
    onPrimary = Color.White,
    secondary = Crepuscule,
    onSecondary = Color.White,
    background = Brume,
    onBackground = Encre,
    surface = Color(0xFFFFFFFF),
    onSurface = Encre,
    surfaceVariant = Color(0xFFE6EEEB),
    onSurfaceVariant = Color(0xFF42585A),
    primaryContainer = Color(0xFFB7DAD4),
    onPrimaryContainer = Color(0xFF0D3532),
    outline = Color(0xFF7C9490),
    secondaryContainer = Color(0xFFDDE3F3),
    onSecondaryContainer = Color(0xFF1F2B4D),
)

private val Sombre: ColorScheme = darkColorScheme(
    primary = LacClair,
    onPrimary = Color(0xFF00201E),
    secondary = CrepusculeClair,
    onSecondary = Color(0xFF1A2540),
    background = NuitLac,
    onBackground = Color(0xFFE2ECEB),
    surface = Color(0xFF182324),
    onSurface = Color(0xFFE2ECEB),
    surfaceVariant = Color(0xFF243233),
    onSurfaceVariant = Color(0xFFB4C8C7),
    primaryContainer = Color(0xFF1F4A46),
    onPrimaryContainer = Color(0xFFD3E9E6),
    outline = Color(0xFF6B8280),
    secondaryContainer = Color(0xFF2E3A5E),
    onSecondaryContainer = Color(0xFFDDE3F3),
)

private val base = Typography()
private val CnvTypography = base.copy(
    headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.Serif),
    headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif),
    headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
)

@Composable
fun CnvTheme(
    sombre: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (sombre) Sombre else Clair,
        typography = CnvTypography,
        content = content,
    )
}
