package io.github.quezka.herald.presentation.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.quezka.herald.R

// look = suite (cadence | quire): m3 tonal, manrope, plain bg, no gradient
// accent indigo `#5b5bd6` light | `#8182f0` dark ; text 2sp > suite <- user vision weak

private val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal), Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold), Font(R.font.manrope_bold, FontWeight.Bold),
)

private val Light = lightColorScheme(
    primary = Color(0xFF5B5BD6), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E2FB), onPrimaryContainer = Color(0xFF1E1A78),
    secondaryContainer = Color(0xFFE3E2FB), onSecondaryContainer = Color(0xFF1E1A78),
    background = Color(0xFFF7F7FB), onBackground = Color(0xFF0B0B10),
    surface = Color(0xFFF7F7FB), onSurface = Color(0xFF0B0B10),
    surfaceVariant = Color(0xFFEAEAF2), onSurfaceVariant = Color(0xFF2E2E36),
    surfaceContainer = Color(0xFFF7F7FB), surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFEAEAF2),
    outline = Color(0xFF8A8A99), outlineVariant = Color(0xFFDADAE6),
    error = Color(0xFFC0202A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE2E3), onErrorContainer = Color(0xFF5C0A0F),
    tertiary = Color(0xFF127A46),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8182F0), onPrimary = Color(0xFF0B0B14),
    primaryContainer = Color(0xFF37356E), onPrimaryContainer = Color(0xFFE4E3FF),
    secondaryContainer = Color(0xFF37356E), onSecondaryContainer = Color(0xFFE4E3FF),
    background = Color(0xFF121218), onBackground = Color(0xFFFAF9FE),
    surface = Color(0xFF121218), onSurface = Color(0xFFFAF9FE),
    surfaceVariant = Color(0xFF2A2A33), onSurfaceVariant = Color(0xFFDADAE3),
    surfaceContainer = Color(0xFF121218), surfaceContainerLow = Color(0xFF1D1D24),
    surfaceContainerHigh = Color(0xFF1D1D24), surfaceContainerHighest = Color(0xFF2A2A33),
    outline = Color(0xFF6A6A78), outlineVariant = Color(0xFF34343E),
    error = Color(0xFFFF8A8F), onError = Color(0xFF2A0004),
    errorContainer = Color(0xFF5C1418), onErrorContainer = Color(0xFFFFDADB),
    tertiary = Color(0xFF4ADE80),
)

private fun type(f: FontFamily) = Typography(
    displaySmall = TextStyle(fontFamily = f, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight(800)),
    headlineMedium = TextStyle(fontFamily = f, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight(700)),
    headlineSmall = TextStyle(fontFamily = f, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight(700)),
    titleLarge = TextStyle(fontFamily = f, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight(700)),
    titleMedium = TextStyle(fontFamily = f, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight(600)),
    titleSmall = TextStyle(fontFamily = f, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight(600)),
    bodyLarge = TextStyle(fontFamily = f, fontSize = 19.sp, lineHeight = 27.sp, fontWeight = FontWeight(400)),
    bodyMedium = TextStyle(fontFamily = f, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight(400)),
    bodySmall = TextStyle(fontFamily = f, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight(500)),
    labelLarge = TextStyle(fontFamily = f, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight(700)),
    labelMedium = TextStyle(fontFamily = f, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight(600)),
    labelSmall = TextStyle(fontFamily = f, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight(600)),
)

private val HeraldType = type(Manrope)

@Composable
fun HeraldTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = HeraldType) {
        // every screen on this surface <- else white window shows in dark
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}
