package app.foscal.ui.location

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.foscal.R

/** The credit that OpenMapTiles (style and tile layout) and OpenStreetMap (data) ask for. */
@Composable
internal fun MapCredit(modifier: Modifier = Modifier) {
    val dataCredit = stringResource(R.string.location_osm_credit)
    // Underlined blue links would be the loudest thing on the map.
    val quiet = TextLinkStyles()
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            buildAnnotatedString {
                withLink(LinkAnnotation.Url("https://openmaptiles.org/", quiet)) { append("© OpenMapTiles") }
                append("  ")
                withLink(LinkAnnotation.Url("https://www.openstreetmap.org/copyright", quiet)) {
                    append(dataCredit)
                }
            },
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
