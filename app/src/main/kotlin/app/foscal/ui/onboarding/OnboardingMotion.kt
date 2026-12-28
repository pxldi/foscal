package app.foscal.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.RenderVectorGroup
import androidx.compose.ui.graphics.vector.VectorConfig
import androidx.compose.ui.graphics.vector.VectorProperty
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import app.foscal.R
import app.foscal.core.ui.theme.Motion

/** The timing of the welcome mark, as plain functions of a progress value so it can be tested. */
internal object OnboardingMotion {
    /** The mark assembling itself. The button under it works from the first frame. */
    const val IntroMillis = 1100

    /** Steps change one after the other: the old one fades out, then the new one fades in. */
    const val StepOutMillis = Motion.DurationShort
    const val StepInMillis = Motion.DurationMedium

    /** Where the mark's ground has finished arriving, as a fraction of the intro. */
    const val GroundEnd = 0.35f
    private const val CellStart = 0.38f
    private const val CellStagger = 0.045f
    private const val CellLength = 0.2f
    const val TodayStart = 0.8f

    /** Progress of a sub-animation running from [start] for [length], clamped to 0..1. */
    fun phase(t: Float, start: Float, length: Float): Float =
        ((t - start) / length).coerceIn(0f, 1f)

    /** An ease-out that overshoots and settles, for things that land. 0 at 0, 1 at 1. */
    fun backOut(x: Float, overshoot: Float = 1.70158f): Float {
        val p = x - 1f
        return 1f + (overshoot + 1f) * p * p * p + overshoot * p * p
    }

    fun easeOut(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

    /** Scale of the squircle the mark sits on. */
    fun groundScale(t: Float): Float = 0.4f + 0.6f * backOut(phase(t, 0f, GroundEnd))

    /** Scale of grid cell [index] (0..7, reading order, today excluded). */
    fun cellScale(t: Float, index: Int): Float =
        backOut(phase(t, CellStart + index * CellStagger, CellLength))

    /** The amber today-dot lands last, with a little more bounce than the cells. */
    fun todayScale(t: Float): Float = backOut(phase(t, TodayStart, 1f - TodayStart), overshoot = 2.6f)
}

/** A 0→1 clock that runs once over [durationMillis], or starts at 1 when [play] is false. */
@Composable
internal fun rememberPlayOnce(play: Boolean, durationMillis: Int): State<Float> {
    val progress = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(progress) {
        if (progress.value < 1f) {
            progress.animateTo(1f, tween(durationMillis, easing = LinearEasing))
        }
    }
    return progress.asState()
}

/**
 * The Foscal mark assembling itself: the ground springs in, the card fades up onto it, the days
 * pop in one after another and today lands last.
 *
 * Rendered from `ic_foscal_badge.xml` itself, with its named groups driven through [VectorConfig],
 * so the animated mark cannot drift from the launcher icon — it has no geometry of its own.
 */
@Composable
internal fun AnimatedFoscalMark(progress: State<Float>, modifier: Modifier = Modifier) {
    val vector = ImageVector.vectorResource(R.drawable.ic_foscal_badge)
    val markScale = 1.39f
    val configs = remember(progress) {
        fun scaled(scale: () -> Float) = object : VectorConfig {
            @Suppress("UNCHECKED_CAST")
            override fun <T> getOrDefault(property: VectorProperty<T>, defaultValue: T): T =
                when (property) {
                    VectorProperty.ScaleX, VectorProperty.ScaleY -> scale() as T
                    else -> defaultValue
                }
        }
        fun faded(alpha: () -> Float) = object : VectorConfig {
            @Suppress("UNCHECKED_CAST")
            override fun <T> getOrDefault(property: VectorProperty<T>, defaultValue: T): T =
                when (property) {
                    VectorProperty.FillAlpha -> alpha() as T
                    else -> defaultValue
                }
        }
        val t = { progress.value }
        buildMap {
            put("ground", scaled { OnboardingMotion.groundScale(t()) })
            put("ground_fill", faded { OnboardingMotion.phase(t(), 0f, 0.12f) })
            put(
                "mark",
                scaled {
                    markScale * (0.82f + 0.18f * OnboardingMotion.easeOut(OnboardingMotion.phase(t(), 0.12f, 0.35f)))
                },
            )
            put("card", faded { OnboardingMotion.phase(t(), 0.15f, 0.2f) })
            put("band", faded { OnboardingMotion.phase(t(), 0.22f, 0.2f) })
            put("tab", faded { OnboardingMotion.phase(t(), 0.28f, 0.2f) })
            repeat(8) { i -> put("cell$i", scaled { OnboardingMotion.cellScale(t(), i) }) }
            put("today", scaled { OnboardingMotion.todayScale(t()) })
        }
    }
    val painter = rememberVectorPainter(
        defaultWidth = vector.defaultWidth,
        defaultHeight = vector.defaultHeight,
        viewportWidth = vector.viewportWidth,
        viewportHeight = vector.viewportHeight,
        name = vector.name,
        autoMirror = vector.autoMirror,
    ) { _, _ ->
        RenderVectorGroup(group = vector.root, configs = configs)
    }
    Image(painter = painter, contentDescription = null, modifier = modifier)
}
