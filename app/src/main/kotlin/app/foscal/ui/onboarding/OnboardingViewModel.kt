package app.foscal.ui.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.foscal.R
import app.foscal.core.data.CalendarPermissionState
import app.foscal.core.data.CalendarRepository
import app.foscal.core.data.UserPreferencesRepository
import app.foscal.core.model.AccentColor
import app.foscal.core.model.ThemeMode
import app.foscal.ui.CalendarColors
import app.foscal.notifications.ReminderFix
import app.foscal.notifications.ReminderFixIntents
import app.foscal.ui.util.UiText
import app.foscal.ui.util.uiText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DAVxStatus { INSTALLED, NOT_INSTALLED }

data class OnboardingUiState(
    val completing: Boolean = false,
    val setupComplete: Boolean = false,
    val finished: Boolean = false,
    val davxStatus: DAVxStatus = DAVxStatus.NOT_INSTALLED,
    val calendarPermissionGranted: Boolean = false,
    /**
     * Whether Android's battery optimization still applies to Foscal.
     *
     * Surfaced during setup rather than left for the user to discover after their first missed
     * reminder: Doze is the single most common reason a correctly scheduled reminder arrives late,
     * and the exemption is far easier to grant while the user is already in a setup frame of mind.
     */
    val batteryOptimized: Boolean = false,
    val mapsEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.Default,
    val accentCustomColor: Int = AccentColor.DEFAULT_CUSTOM_COLOR,
    val error: UiText? = null,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: CalendarRepository,
    private val prefs: UserPreferencesRepository,
    private val permissionState: CalendarPermissionState,
) : ViewModel() {

    private val _internal = MutableStateFlow(
        OnboardingUiState(davxStatus = davxStatus(), batteryOptimized = batteryOptimized()),
    )

    init {
        viewModelScope.launch {
            prefs.themeMode.collect { mode -> _internal.update { it.copy(themeMode = mode) } }
        }
        viewModelScope.launch {
            prefs.accentColor.collect { accent -> _internal.update { it.copy(accentColor = accent) } }
        }
        viewModelScope.launch {
            prefs.accentCustomColor.collect { color ->
                _internal.update { it.copy(accentCustomColor = color) }
            }
        }
    }

    val state: StateFlow<OnboardingUiState> =
        combine(_internal, permissionState.granted) { internal, granted ->
            internal.copy(calendarPermissionGranted = granted)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            _internal.value,
        )

    /** Called after the system permission dialog returns, so the UI reflects the new grant. */
    fun onPermissionResult() {
        permissionState.refresh()
    }

    private fun batteryOptimized(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return !pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Re-reads the exemption. Called when the onboarding screen resumes, because the user grants it
     * on a system screen and the result is only visible once they come back.
     */
    fun refreshBatteryStatus() {
        _internal.update { it.copy(batteryOptimized = batteryOptimized()) }
    }

    /**
     * Opens the exemption prompt for this app, sharing the diagnostics panel's choice of screen so
     * both routes land in the same place rather than each picking their own.
     */
    fun openBatterySettings(): Boolean {
        val intent = ReminderFixIntents
            .intentFor(context, ReminderFix.OPEN_BATTERY_OPTIMIZATION)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return false
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            // Heavily customised ROMs do sometimes ship without it; nothing to do but not crash.
            false
        }
    }

    /** Opt into the OpenStreetMap location picker (the only networked feature). Off by default. */
    fun setMapsEnabled(enabled: Boolean) {
        _internal.update { it.copy(mapsEnabled = enabled) }
        viewModelScope.launch { prefs.setOsmMapsEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _internal.update { it.copy(themeMode = mode) }
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAccentColor(accent: AccentColor) {
        _internal.update { it.copy(accentColor = accent) }
        viewModelScope.launch { prefs.setAccentColor(accent) }
    }

    fun setCustomAccentColor(color: Int) {
        _internal.update { it.copy(accentColor = AccentColor.CUSTOM, accentCustomColor = color) }
        viewModelScope.launch {
            prefs.setAccentCustomColor(color)
            prefs.setAccentColor(AccentColor.CUSTOM)
        }
    }

    private fun davxStatus(): DAVxStatus {
        val pm = context.packageManager
        return try {
            pm.getPackageInfo(DAVX_PACKAGE, 0)
            DAVxStatus.INSTALLED
        } catch (e: PackageManager.NameNotFoundException) {
            DAVxStatus.NOT_INSTALLED
        }
    }

    fun openDavxOrStore(): Boolean {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage(DAVX_PACKAGE)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse(FDROID_DAVX_URL))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            // DAVx⁵ is missing and so is a browser to fetch it with.
            _internal.update { it.copy(error = uiText(R.string.onboarding_error_open_davx)) }
            false
        }
    }

    fun useLocalOnly() {
        if (_internal.value.completing) return
        _internal.update { it.copy(completing = true, error = null) }
        viewModelScope.launch {
            try {
                val color = CalendarColors.pick(0)
                val id = repository.ensureLocalCalendar(
                    name = context.getString(R.string.onboarding_local_calendar_name),
                    color = color,
                )
                if (id == null) {
                    _internal.update {
                        it.copy(
                            completing = false,
                            error = uiText(R.string.onboarding_error_create_calendar),
                        )
                    }
                    return@launch
                }
                _internal.update { it.copy(completing = false, setupComplete = true) }
            } catch (t: Throwable) {
                _internal.update {
                    it.copy(completing = false, error = t.message?.let { m -> UiText.Raw(m) })
                }
            }
        }
    }

    fun useExisting() {
        if (_internal.value.completing) return
        _internal.update { it.copy(completing = true, error = null) }
        viewModelScope.launch {
            _internal.update { it.copy(completing = false, setupComplete = true) }
        }
    }

    fun finishAfterSync() {
        _internal.update { it.copy(setupComplete = true) }
    }

    fun completeOnboarding() {
        if (_internal.value.completing) return
        _internal.update { it.copy(completing = true, error = null) }
        viewModelScope.launch { finishOnboarding() }
    }

    private suspend fun finishOnboarding() {
        prefs.setOnboardingCompleted()
        _internal.update { it.copy(completing = false, finished = true) }
    }

    companion object {
        const val DAVX_PACKAGE = "at.bitfire.davdroid"
        const val FDROID_DAVX_URL = "https://f-droid.org/packages/at.bitfire.davdroid/"
    }
}
