package app.foscal.ui.location

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MapStyleTest {

    private val template = File("src/main/assets/map_style.json").readText()

    @Test
    fun `every colour in the style has a light and a dark value`() {
        assertFalse('@' in MapStyle.fill(template, dark = false))
        assertFalse('@' in MapStyle.fill(template, dark = true))
    }

    @Test
    fun `a token becomes the colour of the theme`() {
        val layer = """{"background-color": "@bg"}"""
        assertEquals("""{"background-color": "#F6F8FB"}""", MapStyle.fill(layer, dark = false))
        assertNotEquals(MapStyle.fill(layer, dark = false), MapStyle.fill(layer, dark = true))
    }
}
