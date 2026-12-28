package app.foscal.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.contentColorFor
import androidx.compose.ui.graphics.Color
import app.foscal.core.model.AccentColor
import app.foscal.core.ui.theme.contrastWith
import app.foscal.core.ui.theme.customAccentTokens
import app.foscal.core.ui.theme.foscalDarkColors
import app.foscal.core.ui.theme.foscalLightColors
import app.foscal.core.ui.theme.tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorsTest {

    private val accents = AccentColor.entries.map { it.name to it.tokens() } +
        listOf(0xFFFDD835, 0xFFC0CA33, 0xFFFFFFFF, 0xFF000000, 0xFF0D47A1, 0xFFE53935)
            .map { "custom ${it.toString(16)}" to customAccentTokens(Color(it)) }

    private val schemes: List<Pair<String, ColorScheme>> = accents.flatMap { (name, tokens) ->
        listOf("$name light" to foscalLightColors(tokens), "$name dark" to foscalDarkColors(tokens))
    }

    @Test
    fun `text on a card is the normal text colour`() {
        schemes.forEach { (name, scheme) ->
            listOf(
                scheme.surfaceContainerLowest,
                scheme.surfaceContainerLow,
                scheme.surfaceContainer,
                scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest,
            ).forEach { assertEquals(name, scheme.onSurface, scheme.contentColorFor(it)) }
        }
    }

    @Test
    fun `a switched-off switch stands out from its card`() {
        schemes.forEach { (name, s) ->
            assertTrue(name, s.outline.contrastWith(s.surfaceContainerLow) >= 3f)
        }
    }

    @Test
    fun `text and button labels can be read with every accent`() {
        val tooClose = schemes.flatMap { (name, s) ->
            listOf(
                "button label" to (s.onPrimary to s.primary),
                "accent on the page" to (s.primary to s.surface),
                "selected chip" to (s.onPrimaryContainer to s.primaryContainer),
                "view button" to (s.onSecondaryContainer to s.secondaryContainer),
                "muted on the page" to (s.onSurfaceVariant to s.surface),
                "muted on a card" to (s.onSurfaceVariant to s.surfaceContainerLow),
                "error on the page" to (s.error to s.surface),
                "error on a card" to (s.error to s.surfaceContainerLow),
                "snackbar action" to (s.inversePrimary to s.inverseSurface),
            ).map { (what, pair) -> "$name, $what" to pair.first.contrastWith(pair.second) }
                .filter { (_, ratio) -> ratio < 4.5f }
        }
        assertTrue(tooClose.joinToString("\n"), tooClose.isEmpty())
    }
}
