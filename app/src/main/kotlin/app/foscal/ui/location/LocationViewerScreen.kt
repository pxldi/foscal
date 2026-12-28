package app.foscal.ui.location

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.R
import app.foscal.location.openInMaps
import app.foscal.ui.feedback.FeedbackSnackbarHost
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

private const val EVENT_ZOOM = 15.0

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationViewerRoute(
    onBack: () -> Unit,
    viewModel: LocationViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val mapView = rememberOsmMapView()

    val pinColor = MaterialTheme.colorScheme.primary.toArgb()
    val pin = remember(pinColor) {
        ContextCompat.getDrawable(context, R.drawable.ic_map_pin)?.mutate()?.apply { setTint(pinColor) }
    }

    // Drop a marker on the event's location and center on it once the geocode resolves.
    LaunchedEffect(state.latitude, state.longitude, pin) {
        val lat = state.latitude
        val lon = state.longitude
        if (lat != null && lon != null) {
            mapView.overlays.removeAll { it is Marker }
            val marker = Marker(mapView).apply {
                position = GeoPoint(lat, lon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = pin
                setInfoWindow(null)
            }
            mapView.overlays.add(marker)
            mapView.controller.setZoom(EVENT_ZOOM)
            mapView.controller.setCenter(GeoPoint(lat, lon))
            mapView.invalidate()
        }
    }

    // The user's own position as a blue dot. It needs a permission, so it waits for the button
    // unless the permission is already there.
    fun hasLocationPermission() = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val myLocation = remember { MyLocationNewOverlay(GpsMyLocationProvider(context), mapView) }
    fun showMyLocation(moveThere: Boolean) {
        if (myLocation !in mapView.overlays) mapView.overlays.add(myLocation)
        myLocation.enableMyLocation()
        if (moveThere) {
            // Runs off the main thread, now or when the first position arrives.
            myLocation.runOnFirstFix {
                mapView.post { myLocation.myLocation?.let(mapView.controller::animateTo) }
            }
        }
        mapView.invalidate()
    }
    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) showMyLocation(moveThere = true) }
    LaunchedEffect(Unit) {
        if (hasLocationPermission()) showMyLocation(moveThere = false)
    }

    Scaffold(
        snackbarHost = { FeedbackSnackbarHost() },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.label.ifBlank { viewModel.locationText },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (state.latitude != null) {
                        IconButton(
                            onClick = {
                                if (hasLocationPermission()) {
                                    showMyLocation(moveThere = true)
                                } else {
                                    locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                        ) {
                            Icon(
                                Icons.Outlined.MyLocation,
                                contentDescription = stringResource(R.string.location_mine),
                            )
                        }
                    }
                    // Hand off to a full maps app for directions/navigation.
                    IconButton(onClick = { openInMaps(context, viewModel.locationText) }) {
                        Icon(
                            Icons.Outlined.Directions,
                            contentDescription = stringResource(R.string.location_open_in_maps),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Without a place there is nothing to show but the whole world, several times over.
            if (state.latitude != null) {
                AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
                MapCredit(Modifier.align(Alignment.BottomEnd).navigationBarsPadding())
            }

            if (state.loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }

            if (state.notFound || state.failed) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (state.failed) {
                            stringResource(R.string.location_lookup_failed)
                        } else {
                            stringResource(R.string.location_not_found, viewModel.locationText)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    if (state.failed) {
                        TextButton(onClick = viewModel::load) {
                            Text(stringResource(R.string.location_try_again))
                        }
                    }
                    TextButton(onClick = { openInMaps(context, viewModel.locationText) }) {
                        Text(stringResource(R.string.location_open_in_maps))
                    }
                }
            }
        }
    }
}
