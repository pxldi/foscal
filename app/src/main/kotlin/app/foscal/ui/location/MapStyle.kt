package app.foscal.ui.location

import android.content.Context

/**
 * Foscal's map style: `assets/map_style.json` with the colours filled in.
 *
 * The file lists what to draw and names a colour as `@water`. Here is what each name means in the
 * light and the dark theme. The tiles hold OpenStreetMap data only and carry no colours.
 */
internal object MapStyle {

    private const val ASSET = "map_style.json"
    private val token = Regex("\"@(\\w+)\"")

    fun json(context: Context, dark: Boolean): String =
        fill(context.assets.open(ASSET).bufferedReader().use { it.readText() }, dark)

    fun fill(template: String, dark: Boolean): String = token.replace(template) { match ->
        val (light, night) = colors.getValue(match.groupValues[1])
        "\"${if (dark) night else light}\""
    }

    private val colors = mapOf(
        "bg" to ("#F6F8FB" to "#1A1D22"),
        "res" to ("#F0F3F8" to "#1E2228"),
        "park" to ("#DCEBDD" to "#20322A"),
        "wood" to ("#D3E6D5" to "#1F3428"),
        "water" to ("#BFD7F5" to "#1B2F4E"),
        "wline" to ("#A9C8EF" to "#24406B"),
        "build" to ("#E3E8EF" to "#292F38"),
        "bline" to ("#D3DAE3" to "#343B46"),
        "road" to ("#FFFFFF" to "#434B57"),
        "casing" to ("#D3DAE3" to "#15181D"),
        "minor" to ("#FFFFFF" to "#363D48"),
        "mcasing" to ("#DDE3EB" to "#1A1D22"),
        "path" to ("#DDE3EB" to "#353C46"),
        "mway" to ("#FFE3A1" to "#7A6330"),
        "mwaycase" to ("#EBC467" to "#15181D"),
        "rail" to ("#CBD3DD" to "#3A414B"),
        "aero" to ("#E5EBF2" to "#262B33"),
        "bound" to ("#A3ADBA" to "#5A6472"),
        "text" to ("#1F2328" to "#E7EAEE"),
        "text2" to ("#5F6975" to "#A9B1BC"),
        "halo" to ("#FFFFFF" to "#15181D"),
        "wtext" to ("#3D66A8" to "#8FB4EE"),
        "num" to ("#808A97" to "#7C8694"),
        "ptext" to ("#3F7A4C" to "#8CC79A"),
    )
}
