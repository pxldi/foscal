package app.foscal.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.foscal.core.ui.R

// Variable fonts, so each weight is a setting of the same file.
@OptIn(ExperimentalTextApi::class)
private fun variableFamily(resId: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = resId,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/** The app's typeface, for everything but the narrow columns below. */
val SofiaSans = variableFamily(R.font.sofia_sans)

/** For event titles in columns too narrow for [SofiaSans]: the week and three-day grids. */
val SofiaSansCondensed = variableFamily(R.font.sofia_sans_condensed)

/** Digits of equal width, for the styles that times are set in, so they line up under each other. */
private const val TabularDigits = "tnum"

// Material's letter spacing is tuned for Roboto and sets this face too loose.
private fun TextStyle.sofia(weight: FontWeight? = fontWeight) =
    copy(fontFamily = SofiaSans, fontWeight = weight, letterSpacing = 0.sp)

private fun TextStyle.sofiaLarge() =
    copy(fontFamily = SofiaSans, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em)

val FoscalTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.sofiaLarge(),
        displayMedium = displayMedium.sofiaLarge(),
        displaySmall = displaySmall.sofiaLarge(),
        headlineLarge = headlineLarge.sofiaLarge(),
        headlineMedium = headlineMedium.sofiaLarge(),
        headlineSmall = headlineSmall.sofiaLarge(),
        titleLarge = titleLarge.sofiaLarge(),
        titleMedium = titleMedium.sofia(FontWeight.SemiBold),
        titleSmall = titleSmall.sofia(FontWeight.SemiBold),
        // One step up from Material's sizes: this face is drawn smaller than Roboto.
        bodyLarge = bodyLarge.sofia().copy(fontSize = 17.sp),
        bodyMedium = bodyMedium.sofia().copy(fontSize = 15.sp, fontFeatureSettings = TabularDigits),
        bodySmall = bodySmall.sofia().copy(fontSize = 13.sp, lineHeight = 17.sp),
        labelLarge = labelLarge.sofia(FontWeight.SemiBold).copy(fontSize = 15.sp, fontFeatureSettings = TabularDigits),
        labelMedium = labelMedium.sofia(FontWeight.SemiBold).copy(fontSize = 13.sp),
        labelSmall = labelSmall.sofia(FontWeight.SemiBold).copy(fontSize = 12.sp, fontFeatureSettings = TabularDigits),
    )
}
