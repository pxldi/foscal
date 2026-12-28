package app.foscal.ui.location

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import java.io.File

/** An OpenStreetMap view that follows the screen's lifecycle and the app's light or dark theme. */
@Composable
internal fun rememberOsmMapView(configure: MapView.() -> Unit = {}): MapView {
    val context = LocalContext.current
    val mapView = remember {
        // osmdroid refuses tile requests without a User-Agent. Its cache stays inside the app, so
        // no storage permission is needed.
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = context.cacheDir
            osmdroidTileCache = File(context.cacheDir, "osmdroid-tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            configure()
        }
    }

    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    LaunchedEffect(mapView, dark) {
        mapView.overlayManager.tilesOverlay.setColorFilter(if (dark) DarkTiles else null)
        mapView.invalidate()
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }
    return mapView
}

/**
 * Inverts the tiles' brightness and turns the hue back by 180 degrees, so water stays blue and
 * parks stay green. Black is lifted to a dark grey, or the ground would be darker than the app
 * around it. OpenStreetMap's own servers have no dark tiles.
 */
private val DarkTiles = ColorMatrixColorFilter(
    ColorMatrix(
        floatArrayOf(
            0.494f, -1.230f, -0.124f, 0f, 249f,
            -0.366f, -0.370f, -0.124f, 0f, 249f,
            -0.366f, -1.230f, 0.736f, 0f, 249f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)
