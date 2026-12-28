package app.foscal.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import app.foscal.core.model.AccentColor

// Every role is set. One left out falls back to Material's own purple-tinted baseline, which is how
// the track of a switched-off Switch came to be pink.
//
// No two container roles may share a value. A Card picks its text colour by looking its container up
// in the scheme, and surfaceVariant is found before surfaceContainerLow: while the two were equal,
// every card title was drawn in the muted onSurfaceVariant and looked disabled.
fun foscalLightColors(accent: AccentTokens) = lightColorScheme(
    primary = accent.primaryLight,
    onPrimary = Color.White,
    primaryContainer = accent.primaryContainerLight,
    onPrimaryContainer = accent.onPrimaryContainerLight,
    secondary = accent.secondaryLight,
    onSecondary = Color.White,
    secondaryContainer = accent.secondaryContainerLight,
    onSecondaryContainer = accent.onSecondaryContainerLight,
    background = FoscalLightSurface,
    onBackground = Color(0xFF1F2328),
    surface = FoscalLightSurface,
    onSurface = Color(0xFF1F2328),
    surfaceTint = accent.primaryLight,
    surfaceVariant = Color(0xFFE1E7EF),
    onSurfaceVariant = Color(0xFF5F6975),
    surfaceBright = Color(0xFFFDFEFF),
    surfaceDim = Color(0xFFDCE2EA),
    surfaceContainerLowest = Color(0xFFFEFFFF),
    surfaceContainerLow = FoscalLightCard,
    surfaceContainer = Color(0xFFEAEFF5),
    surfaceContainerHigh = Color(0xFFE5EBF2),
    surfaceContainerHighest = Color(0xFFDFE6EE),
    tertiary = accent.secondaryLight,
    onTertiary = Color.White,
    tertiaryContainer = accent.secondaryContainerLight,
    onTertiaryContainer = accent.onSecondaryContainerLight,
    inverseSurface = Color(0xFF2B3037),
    inverseOnSurface = Color(0xFFF0F3F7),
    inversePrimary = accent.primaryDark,
    // 3:1 on a card: this is the thumb and border of a switched-off Switch.
    outline = Color(0xFF808A97),
    outlineVariant = FoscalLightOutline,
    error = Color(0xFFC92A2A),
    onError = Color.White,
    errorContainer = Color(0xFFFFE3E1),
    onErrorContainer = Color(0xFF6B1210),
)

fun foscalDarkColors(accent: AccentTokens) = darkColorScheme(
    primary = accent.primaryDark,
    onPrimary = accent.onPrimaryDark,
    primaryContainer = accent.primaryContainerDark,
    onPrimaryContainer = accent.onPrimaryContainerDark,
    secondary = accent.secondaryDark,
    onSecondary = accent.onPrimaryDark,
    secondaryContainer = accent.secondaryContainerDark,
    onSecondaryContainer = accent.onSecondaryContainerDark,
    background = FoscalDarkSurface,
    onBackground = Color(0xFFE7EAEE),
    surface = FoscalDarkSurface,
    onSurface = Color(0xFFE7EAEE),
    surfaceTint = accent.primaryDark,
    surfaceVariant = Color(0xFF353C46),
    onSurfaceVariant = Color(0xFFA9B1BC),
    surfaceBright = Color(0xFF3A414B),
    surfaceDim = Color(0xFF15181D),
    surfaceContainerLowest = Color(0xFF111419),
    surfaceContainerLow = FoscalDarkCard,
    surfaceContainer = Color(0xFF262B33),
    surfaceContainerHigh = Color(0xFF2E343D),
    surfaceContainerHighest = Color(0xFF373E48),
    tertiary = accent.secondaryDark,
    onTertiary = accent.onPrimaryDark,
    tertiaryContainer = accent.secondaryContainerDark,
    onTertiaryContainer = accent.onSecondaryContainerDark,
    inverseSurface = Color(0xFFE7EAEE),
    inverseOnSurface = Color(0xFF1F2328),
    inversePrimary = accent.onPrimaryContainerLight,
    outline = Color(0xFF7C8694),
    outlineVariant = FoscalDarkOutline,
    error = Color(0xFFFF6B66),
    onError = Color(0xFF3B0605),
    errorContainer = Color(0xFF5C1715),
    onErrorContainer = Color(0xFFFFDAD7),
)

/**
 * Whether the app is currently rendering dark. Reads the resolved theme — which the user can force
 * to Light or Dark in Settings — where [isSystemInDarkTheme] would only ever report the OS setting
 * and so disagree with the rest of the UI. Anything outside this file that needs to branch on
 * light/dark must read this, never [isSystemInDarkTheme].
 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

@Composable
fun FoscalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    accent: AccentColor = AccentColor.Default,
    customSeed: Color? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val tokens = if (accent == AccentColor.CUSTOM && customSeed != null) {
        customAccentTokens(customSeed)
    } else {
        accent.tokens()
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> foscalDarkColors(tokens)
        else -> foscalLightColors(tokens)
    }
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FoscalTypography,
            shapes = FoscalShapes,
            content = content,
        )
    }
}

/** Maps a persisted [AccentColor] preset to its light/dark color tokens. */
fun AccentColor.tokens(): AccentTokens = when (this) {
    AccentColor.COBALT -> CobaltAccent
    AccentColor.VIOLET -> VioletAccent
    AccentColor.FOREST -> ForestAccent
    // CUSTOM has no fixed tokens; callers pass the seed to customAccentTokens. Fall back to the
    // default preset if a seed isn't supplied.
    AccentColor.CUSTOM -> CobaltAccent
}

/**
 * Derives a full accent from a single [seed] color by blending it toward white/black, so any
 * user-picked color yields a coherent light/dark palette without hand-tuning each token.
 *
 * In light mode the accent carries white button labels and is drawn as text on white, so a light
 * seed such as yellow is darkened until both can be read. Dark mode does the reverse for a dark one.
 */
fun customAccentTokens(seed: Color): AccentTokens = AccentTokens(
    primaryLight = seed.readableOn(Color.White, toward = Color.Black),
    primaryContainerLight = lerp(seed, Color.White, 0.86f),
    onPrimaryContainerLight = lerp(seed, Color.Black, 0.62f),
    // Against the lightest dark surface it is drawn on: dialogs, and the snackbar in light mode.
    primaryDark = lerp(seed, Color.White, 0.55f)
        .readableOn(Color(0xFF2E343D), toward = Color.White),
    onPrimaryDark = lerp(seed, Color.Black, 0.82f),
    primaryContainerDark = lerp(seed, Color.Black, 0.58f),
    onPrimaryContainerDark = lerp(seed, Color.White, 0.80f),
    // A step off the seed rather than a second hue: the presets pair their primary with a chosen
    // companion, and there is no way to choose one on the user's behalf from a single colour that
    // would not be a guess. Lighter and quieter is the safe reading of "secondary".
    secondaryLight = lerp(seed, Color.Black, 0.24f),
    secondaryContainerLight = lerp(seed, Color.White, 0.80f),
    onSecondaryContainerLight = lerp(seed, Color.Black, 0.70f),
    secondaryDark = lerp(seed, Color.White, 0.42f),
    secondaryContainerDark = lerp(seed, Color.Black, 0.66f),
    onSecondaryContainerDark = lerp(seed, Color.White, 0.72f),
)

/** Moves this colour [toward] black or white until it has the 4.5:1 contrast text needs. */
private fun Color.readableOn(background: Color, toward: Color): Color {
    var amount = 0f
    var color = this
    while (color.contrastWith(background) < 4.5f && amount < 1f) {
        amount += 0.02f
        color = lerp(this, toward, amount)
    }
    return color
}

/** WCAG contrast ratio between two opaque colours, 1 to 21. */
fun Color.contrastWith(other: Color): Float {
    val a = luminance()
    val b = other.luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

/**
 * Amber where it is drawn as text rather than as a fill — weekend labels, today's weekday.
 *
 * The light form is the brand amber darkened until it clears 4.5:1 on white. The gold this
 * replaced sat at 2.5:1, which was both off-palette and not actually readable.
 */
@Composable
fun amberTextColor(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
    if (darkTheme) AmberTextDark else AmberTextLight

/** Weekend day-of-week label colour. */
@Composable
fun weekendLabelColor(darkTheme: Boolean = LocalIsDarkTheme.current): Color =
    amberTextColor(darkTheme)

/**
 * The filled disc marking today, and the ink on it.
 *
 * Amber rather than the accent, so the icon on the home screen is a literal preview of the app —
 * and so that today stops looking like a selected day, which was the other blue disc.
 */
@Composable
fun todayDiscColor(): Color = FoscalAmber

@Composable
fun onTodayDiscColor(): Color = AmberInk
