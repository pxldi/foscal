package app.foscal.ui.onboarding

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.R
import app.foscal.core.data.CalendarPermissionState
import app.foscal.core.model.AccentColor
import app.foscal.core.model.ThemeMode
import app.foscal.core.ui.theme.Motion
import app.foscal.ui.permission.CalendarAccessOff
import app.foscal.ui.permission.isDeniedForGood
import app.foscal.ui.permission.openAppSettings
import app.foscal.ui.permission.openNotificationSettings
import app.foscal.ui.settings.AccentPicker
import app.foscal.ui.settings.ActionRow
import app.foscal.ui.settings.ThemeModePicker
import app.foscal.ui.settings.ToggleRow
import app.foscal.ui.util.asString
import app.foscal.ui.util.rememberReducedMotion

private enum class OnboardingStep { WELCOME, CALENDARS, PREFERENCES }

@Composable
fun OnboardingRoute(
    onContinue: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Saveable so a rotation mid-setup does not send the user back to the welcome screen.
    var step by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }
    val reducedMotion = rememberReducedMotion()
    // The intro plays once. A rotation rebuilds the welcome step, and replaying the mark assembling
    // itself there would read as the app restarting.
    var introPlayed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { introPlayed = true }
    val playIntro = remember { !introPlayed && !reducedMotion }

    // After two denials "Get started" relaunched a request Android no longer shows, so the button
    // did nothing at all. This switches the welcome step to a way out through settings.
    var calendarDeniedForGood by rememberSaveable { mutableStateOf(false) }
    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.onPermissionResult()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) {
            step = OnboardingStep.CALENDARS
        } else {
            calendarDeniedForGood = isDeniedForGood(context, Manifest.permission.READ_CALENDAR)
        }
    }

    var notificationsAllowed by remember { mutableStateOf(hasNotificationPermission(context)) }
    // The same dead end for notifications: the switch relaunched a request Android no longer shows.
    var notificationsDeniedForGood by rememberSaveable { mutableStateOf(false) }
    // Set while the user is in notification settings, so the switch catches up on the way back.
    var awaitingNotificationSettings by rememberSaveable { mutableStateOf(false) }
    val openNotificationSettingsAndWait = {
        awaitingNotificationSettings = openNotificationSettings(context)
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
        notificationsDeniedForGood =
            !granted && isDeniedForGood(context, Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(state.calendarPermissionGranted, step) {
        if (step == OnboardingStep.WELCOME && state.calendarPermissionGranted) {
            step = OnboardingStep.CALENDARS
        }
    }

    LaunchedEffect(state.setupComplete) {
        // Only from the calendar step: the view model outlives a rotation, so this runs again.
        if (state.setupComplete && step == OnboardingStep.CALENDARS) step = OnboardingStep.PREFERENCES
    }

    LaunchedEffect(state.finished) {
        if (state.finished) onContinue()
    }

    // The battery exemption is granted on a system screen, so its result only becomes visible on
    // the way back into the app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshBatteryStatus()
        if (awaitingNotificationSettings) {
            awaitingNotificationSettings = false
            notificationsAllowed = hasNotificationPermission(context)
            if (notificationsAllowed) notificationsDeniedForGood = false
        }
    }

    val noBatterySettings = stringResource(R.string.onboarding_no_battery_settings)
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            StepProgress(active = step.ordinal, reducedMotion = reducedMotion)
            AnimatedContent(
                targetState = step,
                // The new step waits for the old one to be gone, so the two never overlap.
                transitionSpec = {
                    val arrive = tween<Float>(
                        OnboardingMotion.StepInMillis,
                        delayMillis = OnboardingMotion.StepOutMillis,
                    )
                    val slide = tween<IntOffset>(
                        OnboardingMotion.StepInMillis,
                        delayMillis = OnboardingMotion.StepOutMillis,
                    )
                    (
                        fadeIn(arrive) +
                            slideInHorizontally(slide) { width -> width / 6 }
                        ) togetherWith (
                        fadeOut(tween(OnboardingMotion.StepOutMillis)) +
                            slideOutHorizontally(tween(OnboardingMotion.StepOutMillis)) { width -> -width / 6 }
                        )
                },
                modifier = Modifier.weight(1f),
                label = "onboardingStep",
            ) { current ->
                when (current) {
                    OnboardingStep.WELCOME -> WelcomeStep(
                        play = playIntro,
                        accessOff = calendarDeniedForGood,
                        onOpenSettings = { openAppSettings(context) },
                        onStart = {
                            if (state.calendarPermissionGranted) {
                                step = OnboardingStep.CALENDARS
                            } else {
                                calendarPermissionLauncher.launch(
                                    CalendarPermissionState.REQUIRED_PERMISSIONS,
                                )
                            }
                        },
                    )
                    OnboardingStep.CALENDARS -> CalendarSetupStep(
                        state = state,
                        onUseLocal = viewModel::useLocalOnly,
                        onUseExisting = viewModel::useExisting,
                        onUseDavx = {
                            if (viewModel.openDavxOrStore()) viewModel.finishAfterSync()
                        },
                    )
                    OnboardingStep.PREFERENCES -> PreferencesStep(
                        state = state,
                        onThemeSelect = viewModel::setThemeMode,
                        onAccentSelect = viewModel::setAccentColor,
                        onCustomAccentPick = viewModel::setCustomAccentColor,
                        notificationsAllowed = notificationsAllowed,
                        notificationsDeniedForGood = notificationsDeniedForGood,
                        onAllowNotifications = {
                            if (notificationsDeniedForGood ||
                                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                            ) {
                                openNotificationSettingsAndWait()
                            } else {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenBatterySettings = {
                            if (!viewModel.openBatterySettings()) {
                                Toast.makeText(
                                    context,
                                    noBatterySettings,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onMapsToggle = viewModel::setMapsEnabled,
                        onDone = viewModel::completeOnboarding,
                    )
                }
            }
        }
    }
}

/** Three segments, filled up to the current step. */
@Composable
private fun StepProgress(active: Int, reducedMotion: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(OnboardingStep.entries.size) { index ->
            val fill by animateFloatAsState(
                targetValue = if (index <= active) 1f else 0f,
                animationSpec = if (reducedMotion) snap() else tween(Motion.DurationLong),
                label = "stepFill",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fill)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

/** Scrolling content with [button] held at the bottom of the screen, where it is always reachable. */
@Composable
private fun StepPage(
    button: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            content = content,
        )
        if (button != null) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) { button() }
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        Text(label)
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WelcomeStep(
    play: Boolean,
    accessOff: Boolean,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit,
) {
    val intro = rememberPlayOnce(play, OnboardingMotion.IntroMillis)
    StepPage(
        button = if (accessOff) {
            null
        } else {
            { StepButton(stringResource(R.string.onboarding_continue), onStart) }
        },
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(48.dp))
            AnimatedFoscalMark(intro, Modifier.size(80.dp))
            Spacer(Modifier.height(24.dp))
            Text("Foscal", style = MaterialTheme.typography.displaySmall)
            Text(
                stringResource(R.string.onboarding_tagline),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.onboarding_intro),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            if (accessOff) {
                Spacer(Modifier.height(16.dp))
                CalendarAccessOff(onOpenSettings = onOpenSettings, modifier = Modifier.fillMaxWidth())
            } else {
                Text(
                    stringResource(R.string.onboarding_permission_next),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun CalendarSetupStep(
    state: OnboardingUiState,
    onUseLocal: () -> Unit,
    onUseExisting: () -> Unit,
    onUseDavx: () -> Unit,
) {
    val davxInstalled = state.davxStatus == DAVxStatus.INSTALLED
    StepPage {
        StepTitle(
            stringResource(R.string.onboarding_calendars_title),
            stringResource(R.string.onboarding_calendars_subtitle),
        )
        HorizontalDivider()
        ActionRow(
            title = stringResource(R.string.onboarding_use_existing_title),
            subtitle = stringResource(R.string.onboarding_use_existing_subtitle),
            enabled = !state.completing,
            onClick = onUseExisting,
        )
        HorizontalDivider()
        ActionRow(
            title = stringResource(
                if (davxInstalled) R.string.onboarding_caldav_open else R.string.onboarding_caldav_install,
            ),
            subtitle = stringResource(
                if (davxInstalled) {
                    R.string.onboarding_caldav_subtitle_installed
                } else {
                    R.string.onboarding_caldav_subtitle_missing
                },
            ),
            enabled = !state.completing,
            onClick = onUseDavx,
        )
        HorizontalDivider()
        ActionRow(
            title = stringResource(R.string.onboarding_new_calendar_title),
            subtitle = stringResource(R.string.onboarding_new_calendar_subtitle),
            enabled = !state.completing,
            onClick = onUseLocal,
        )
        HorizontalDivider()
        StepStatus(state)
    }
}

/** What a step is doing, or what went wrong with it. */
@Composable
private fun StepStatus(state: OnboardingUiState) {
    if (state.completing) {
        Text(
            stringResource(R.string.onboarding_setting_up),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
    }
    state.error?.let {
        Text(
            it.asString(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
    }
}

@Composable
private fun PreferencesStep(
    state: OnboardingUiState,
    onThemeSelect: (ThemeMode) -> Unit,
    onAccentSelect: (AccentColor) -> Unit,
    onCustomAccentPick: (Int) -> Unit,
    notificationsAllowed: Boolean,
    notificationsDeniedForGood: Boolean,
    onAllowNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onMapsToggle: (Boolean) -> Unit,
    onDone: () -> Unit,
) {
    StepPage(
        button = {
            StepButton(stringResource(R.string.onboarding_done), onDone, enabled = !state.completing)
        },
    ) {
        StepTitle(
            stringResource(R.string.onboarding_personalize_title),
            stringResource(R.string.onboarding_personalize_subtitle),
        )
        ThemeModePicker(
            selected = state.themeMode,
            onSelect = onThemeSelect,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
        AccentPicker(
            selected = state.accentColor,
            customColor = state.accentCustomColor,
            onSelectPreset = onAccentSelect,
            onPickCustom = onCustomAccentPick,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
        // A row and not a switch: Android grants this once, and the app cannot take it back.
        ActionRow(
            title = stringResource(
                if (notificationsAllowed) {
                    R.string.onboarding_reminders_allowed
                } else {
                    R.string.onboarding_reminders_allow
                },
            ),
            subtitle = stringResource(
                if (!notificationsAllowed && notificationsDeniedForGood) {
                    R.string.onboarding_notifications_off_subtitle
                } else {
                    R.string.onboarding_reminders_subtitle
                },
            ),
            enabled = !notificationsAllowed,
            onClick = onAllowNotifications,
        )
        if (notificationsAllowed && state.batteryOptimized) {
            ActionRow(
                title = stringResource(R.string.onboarding_battery_button),
                subtitle = stringResource(R.string.onboarding_battery_subtitle),
                onClick = onOpenBatterySettings,
            )
        }
        ToggleRow(
            title = stringResource(R.string.onboarding_maps_title),
            subtitle = stringResource(R.string.onboarding_maps_subtitle),
            checked = state.mapsEnabled,
            onToggle = onMapsToggle,
        )
        StepStatus(state)
    }
}

/** Whether reminder notifications may be shown — always true before Android 13's runtime grant. */
private fun hasNotificationPermission(context: android.content.Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
