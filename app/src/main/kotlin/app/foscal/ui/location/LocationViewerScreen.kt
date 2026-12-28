package app.foscal.ui.location

import android.Manifest
import android.content.Context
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.R
import app.foscal.location.openInMaps
import app.foscal.ui.feedback.FeedbackSnackbarHost

private const val EVENT_ZOOM = 15.0

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationViewerRoute(
    onBack: () -> Unit,
    viewModel: LocationViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The user's own position needs a permission, so it waits for the button unless the
    // permission is already there. Each tap counts up and moves the map there again.
    var locationAllowed by remember { mutableStateOf(hasLocationPermission(context)) }
    var locationTaps by rememberSaveable { mutableIntStateOf(0) }
    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        locationAllowed = granted
        if (granted) locationTaps++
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
                                if (locationAllowed) {
                                    locationTaps++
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
                // The map runs on behind the navigation bar.
                .padding(top = padding.calculateTopPadding()),
        ) {
            // Without a place there is nothing to show but the whole world.
            val latitude = state.latitude
            val longitude = state.longitude
            if (latitude != null && longitude != null) {
                EventMap(latitude, longitude, locationAllowed, locationTaps)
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

/** The map with a pin at the event, and the user's position if [locationAllowed]. */
@Composable
private fun EventMap(
    latitude: Double,
    longitude: Double,
    locationAllowed: Boolean,
    locationTaps: Int,
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val map = rememberFoscalMapState(MapCamera(latitude, longitude, EVENT_ZOOM))
    // A new style starts empty, so the pin and the position go in again.
    LaunchedEffect(map.style) {
        map.style?.addPin(context, latitude, longitude, accent)
    }
    // A rotation keeps the count, and must not move the map again.
    var handledTaps by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(map.style, locationAllowed, locationTaps) {
        if (locationAllowed && map.style != null) {
            map.showMyLocation(context, accent, follow = locationTaps != handledTaps)
            handledTaps = locationTaps
        }
    }
    FoscalMap(map, Modifier.fillMaxSize())
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
