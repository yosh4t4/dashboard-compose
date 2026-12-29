package local.dashboard.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/** A fixed dark scheme on green and yellow: always readable, and not glaring on a screen that is never off. */
private val Colors = darkColorScheme(
    primary = Color(0xFFF2C46D), onPrimary = Color(0xFF3F2E00), primaryContainer = Color(0xFF574419), onPrimaryContainer = Color(0xFFFFDF9E),
    secondary = Color(0xFFB4CCC3), onSecondary = Color(0xFF1F352F), secondaryContainer = Color(0xFF2F4640), onSecondaryContainer = Color(0xFFD0E8DF),
    tertiary = Color(0xFF8CC0E2), onTertiary = Color(0xFF00344E), tertiaryContainer = Color(0xFF1B4B68), onTertiaryContainer = Color(0xFFC6E7FF),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410), errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF0C1312), onBackground = Color(0xFFE9EFEA), surface = Color(0xFF0C1312), onSurface = Color(0xFFE9EFEA),
    surfaceVariant = Color(0xFF3B4945), onSurfaceVariant = Color(0xFFA5B5AF), outline = Color(0xFF6F807A), outlineVariant = Color(0xFF35433F),
    surfaceContainerLowest = Color(0xFF070D0C), surfaceContainerLow = Color(0xFF131C1A), surfaceContainer = Color(0xFF17211F),
    surfaceContainerHigh = Color(0xFF1F2B28), surfaceContainerHighest = Color(0xFF2A3733),
    inverseSurface = Color(0xFFDDE5E0), inverseOnSurface = Color(0xFF2A3230), inversePrimary = Color(0xFF7A5900), scrim = Color.Black, surfaceTint = Color(0xFFB4CCC3),
)

/** Red for days off. Not the error colour, so a holiday never looks like a failure. */
val ColorScheme.dayOff get() = Color(0xFFFF7A6E)
val ColorScheme.dayOffContainer get() = Color(0xFF6E2620)
val ColorScheme.onDayOffContainer get() = Color(0xFFFFDAD4)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, localeList = LocaleList("ja"),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Material's roles, a little larger than usual because the screen is read from a distance. */
private val Type = Typography(
    displayLarge = style(64, 64, FontWeight.Light), displayMedium = style(52, 52, FontWeight.Light), displaySmall = style(40, 48, FontWeight.Light),
    headlineLarge = style(32, 40), headlineMedium = style(25, 34), headlineSmall = style(24, 32),
    titleLarge = style(21, 28), titleMedium = style(18, 26), titleSmall = style(16, 22),
    bodyLarge = style(17, 24), bodyMedium = style(15, 21), bodySmall = style(14, 20),
    labelLarge = style(15, 20), labelMedium = style(14, 20), labelSmall = style(13, 18),
)

/** The layout is drawn for a fixed screen, so the system's font size does not change it. */
@Composable
fun DashboardTheme(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
        MaterialTheme(Colors, typography = Type) { Surface(content = content) }
    }
}

const val EVEN_DIGITS = "tnum"
fun TextStyle.evenDigits() = copy(fontFeatureSettings = EVEN_DIGITS)
