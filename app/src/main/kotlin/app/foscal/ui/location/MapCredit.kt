package app.foscal.ui.location

import android.content.ActivityNotFoundException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.foscal.R

private const val COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"

/** The credit OpenStreetMap's licence asks for on every map drawn from its data. */
@Composable
internal fun MapCredit(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Surface(
        modifier = modifier.clickable {
            try {
                uriHandler.openUri(COPYRIGHT_URL)
            } catch (_: IllegalArgumentException) {
                // No browser. The credit itself is what the licence needs.
            } catch (_: ActivityNotFoundException) {
                // The same, as older Compose versions report it.
            }
        },
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            stringResource(R.string.location_osm_credit),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
