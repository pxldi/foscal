package app.foscal.ui.location

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.foscal.R
import java.io.File
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

/** A point on the map and how close to look at it. */
internal data class MapCamera(val latitude: Double, val longitude: Double, val zoom: Double)

/** The state of one [FoscalMap]. The camera survives a rotation, which builds a new map view. */
@Stable
internal class FoscalMapState(start: MapCamera) {
    /** What the map shows now, or will show once it is ready. */
    var camera = start
        private set

    private var map by mutableStateOf<MapLibreMap?>(null)

    /** Null until the style has loaded, and again for a moment when the theme changes. */
    var style by mutableStateOf<Style?>(null)
        private set

    fun moveTo(target: MapCamera) {
        camera = target
        map?.moveCamera(CameraUpdateFactory.newCameraPosition(target.toPosition()))
    }

    fun attach(ready: MapLibreMap) {
        ready.moveCamera(CameraUpdateFactory.newCameraPosition(camera.toPosition()))
        ready.addOnCameraIdleListener { readCamera(ready) }
        map = ready
    }

    fun detach() {
        map = null
        style = null
    }

    fun load(json: String) {
        val target = map ?: return
        style = null
        target.setStyle(Style.Builder().fromJson(json)) { style = it }
    }

    val isAttached: Boolean get() = map != null

    /** The point in the middle of the screen. Read from the map, which may still be moving. */
    fun center(): MapCamera {
        map?.let(::readCamera)
        return camera
    }

    /** Shows the user's position as a dot. Call only with the location permission granted. */
    @SuppressLint("MissingPermission")
    fun showMyLocation(context: Context, color: Color, follow: Boolean) {
        val component = map?.locationComponent ?: return
        val current = style ?: return
        try {
            component.activateLocationComponent(
                LocationComponentActivationOptions.builder(context, current)
                    .locationComponentOptions(
                        LocationComponentOptions.builder(context)
                            .foregroundTintColor(color.toArgb())
                            .accuracyColor(color.toArgb())
                            // A phone lying still sends no new position, and the dot would turn grey.
                            .enableStaleState(false)
                            .build(),
                    )
                    .useDefaultLocationEngine(true)
                    .build(),
            )
            component.isLocationComponentEnabled = true
            if (follow) {
                // Moves there now, or as soon as the phone knows where it is. Dragging the map ends it.
                component.setCameraMode(CameraMode.TRACKING, FOLLOW_MILLIS, MY_LOCATION_ZOOM, null, null, null)
            }
        } catch (_: SecurityException) {
            // The permission went away in the meantime.
        }
    }

    private fun readCamera(from: MapLibreMap) {
        val position = from.cameraPosition
        val target = position.target ?: return
        camera = MapCamera(target.latitude, target.longitude, position.zoom)
    }

    private fun MapCamera.toPosition() =
        CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(zoom).build()

    companion object {
        private const val FOLLOW_MILLIS = 600L
        private const val MY_LOCATION_ZOOM = 13.0

        val Saver = Saver<FoscalMapState, DoubleArray>(
            save = { it.camera.run { doubleArrayOf(latitude, longitude, zoom) } },
            restore = { (latitude, longitude, zoom) -> FoscalMapState(MapCamera(latitude, longitude, zoom)) },
        )
    }
}

@Composable
internal fun rememberFoscalMapState(start: MapCamera): FoscalMapState =
    rememberSaveable(saver = FoscalMapState.Saver) { FoscalMapState(start) }

/** An OpenStreetMap map in the app's colours. The caller draws the credit, see [MapCredit]. */
@Composable
internal fun FoscalMap(state: FoscalMapState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val background = MaterialTheme.colorScheme.surface
    val mapView = remember {
        // The cache of the map library used until v0.17, which nothing reads any more.
        File(context.cacheDir, "osmdroid-tiles").deleteRecursively()
        MapLibre.getInstance(context)
        val options = MapLibreMapOptions.createFromAttributes(context)
            // A SurfaceView would cut through the screen transition.
            .textureMode(true)
            .foregroundLoadColor(background.toArgb())
            .logoEnabled(false)
            .attributionEnabled(false)
            .compassEnabled(false)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
        MapView(context, options).apply {
            onCreate(null)
            getMapAsync(state::attach)
        }
    }

    val dark = background.luminance() < 0.5f
    LaunchedEffect(state.isAttached, dark) {
        if (state.isAttached) state.load(MapStyle.json(context, dark))
    }

    DisposableEffect(mapView, lifecycle) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> { mapView.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            state.detach()
            mapView.onDestroy()
        }
    }
    AndroidView(factory = { mapView }, modifier = modifier)
}

/** Draws the pin at a point. */
internal fun Style.addPin(context: Context, latitude: Double, longitude: Double, color: Color) {
    val pin = ContextCompat.getDrawable(context, R.drawable.ic_map_pin)?.mutate() ?: return
    pin.setTint(color.toArgb())
    addImage(PIN, pin.toBitmap())
    addSource(GeoJsonSource(PIN, Point.fromLngLat(longitude, latitude)))
    addLayer(
        SymbolLayer(PIN, PIN).withProperties(
            PropertyFactory.iconImage(PIN),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
        ),
    )
}

private const val PIN = "foscal-pin"
