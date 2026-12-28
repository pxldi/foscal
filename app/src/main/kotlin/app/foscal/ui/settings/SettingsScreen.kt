package app.foscal.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.BuildConfig
import app.foscal.R
import app.foscal.core.model.Calendar
import app.foscal.core.model.Ics
import app.foscal.core.model.ThemeMode
import app.foscal.ics.IcsTransfer
import app.foscal.ui.CalendarColors
import app.foscal.ui.calendars.CalendarRow
import app.foscal.ui.calendars.CalendarsUiState
import app.foscal.ui.calendars.CalendarsViewModel
import app.foscal.ui.calendars.PendingDelete
import app.foscal.ui.calendars.TransferState
import app.foscal.ui.common.ReminderDurationDialog
import app.foscal.ui.contrastColor
import app.foscal.ui.feedback.FeedbackSnackbarHost
import app.foscal.ui.home.BehaviourViewModel
import app.foscal.ui.util.UiText
import app.foscal.ui.util.asString
import app.foscal.ui.util.reminderLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    section: SettingsSection?,
    onOpenSection: (SettingsSection) -> Unit,
    onBack: () -> Unit,
    viewModel: CalendarsViewModel = hiltViewModel(),
    behaviourViewModel: BehaviourViewModel = hiltViewModel(),
    eventStyleViewModel: EventStyleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val behaviour by behaviourViewModel.state.collectAsStateWithLifecycle()
    val eventStyle by eventStyleViewModel.state.collectAsStateWithLifecycle()
    // One calendar open at a time: the per-calendar panel is tall, and several expanded at once
    // turns the list into something you have to scroll to find anything in.
    var expandedCalendarId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingCalendar by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { FeedbackSnackbarHost() },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(section?.title ?: R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (section) {
                null -> settingsIndex(onOpenSection)
                SettingsSection.Appearance -> {
                    item { SectionHeader(stringResource(R.string.settings_header_app)) }
                    appearanceSection(state, viewModel)
                    item { SectionHeader(stringResource(R.string.settings_header_grid)) }
                    item {
                        CalendarStyleSettings(state = eventStyle, viewModel = eventStyleViewModel)
                    }
                }
                SettingsSection.Behaviour -> {
                    item { SectionHeader(stringResource(R.string.settings_header_calendar)) }
                    item {
                        CalendarViewSettings(
                            state = behaviour,
                            viewModel = behaviourViewModel,
                            use24HourClock = state.use24HourClock,
                            onUse24HourClock = viewModel::setUse24HourClock,
                        )
                    }
                    item { SectionHeader(stringResource(R.string.settings_header_new_events)) }
                    item {
                        NewEventSettings(
                            state = behaviour,
                            viewModel = behaviourViewModel,
                            calendars = state.items,
                            mapsEnabled = state.osmMapsEnabled,
                            onMapsEnabled = viewModel::setOsmMapsEnabled,
                        )
                    }
                }
                SettingsSection.Calendars -> calendarsSection(
                    state = state,
                    viewModel = viewModel,
                    expandedCalendarId = expandedCalendarId,
                    onExpand = { id -> expandedCalendarId = if (expandedCalendarId == id) null else id },
                    onAddCalendar = { addingCalendar = true },
                    onEditCalendar = { cal -> viewModel.startEdit(cal.id, cal.displayName, cal.color) },
                    onDeleteCalendar = { cal -> viewModel.confirmDelete(cal.id, cal.displayName) },
                )
                SettingsSection.Reminders -> remindersSection(state, viewModel)
                SettingsSection.Transfer -> item {
                    ImportExportSection(
                        rows = state.items,
                        eventCounts = state.eventCounts,
                        createdForImport = state.createdForImport,
                        createError = state.createError,
                        transfer = state.transfer,
                        onLoadCounts = { viewModel.loadEventCounts() },
                        onExport = { uri, ids -> viewModel.exportTo(uri, ids) },
                        onImport = { uri, calendarId -> viewModel.importFrom(uri, calendarId) },
                        onCreateForImport = { name, color ->
                            viewModel.createCalendarForImport(name, color)
                        },
                        onCreatedConsumed = { viewModel.consumeCreatedCalendar() },
                        onDismissMessage = { viewModel.dismissTransferMessage() },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                SettingsSection.About -> item { AboutSection() }
            }
        }

        if (addingCalendar) {
            CalendarDialog(
                title = stringResource(R.string.settings_calendar_new),
                confirmLabel = stringResource(R.string.action_add),
                initialName = "",
                initialColor = CalendarColors.pick(0),
                error = state.createError,
                onDismiss = {
                    addingCalendar = false
                    viewModel.dismissCreateError()
                },
                onConfirm = { name, color ->
                    viewModel.createCalendar(name, color)
                    addingCalendar = false
                },
            )
        }

        state.editing?.let { editing ->
            CalendarDialog(
                title = stringResource(R.string.settings_calendar_edit),
                confirmLabel = stringResource(R.string.action_save),
                initialName = editing.name,
                initialColor = editing.color,
                error = state.createError,
                onDismiss = viewModel::dismissEdit,
                onConfirm = { name, color ->
                    viewModel.saveCalendar(editing.calendarId, name, color)
                },
            )
        }

        state.pendingDelete?.let { pending ->
            DeleteCalendarDialog(
                pending = pending,
                onDismiss = viewModel::dismissDelete,
                onConfirm = { viewModel.deleteCalendar(pending.calendarId) },
            )
        }
    }
}

private fun LazyListScope.settingsIndex(onOpen: (SettingsSection) -> Unit) {
    items(SettingsSection.entries, key = { it.name }) { section ->
        SectionRow(section = section, onClick = { onOpen(section) })
    }
}

@Composable
private fun SectionRow(section: SettingsSection, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(section.title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun LazyListScope.appearanceSection(
    state: CalendarsUiState,
    viewModel: CalendarsViewModel,
) {
    // Material You needs a wallpaper-derived palette the platform only exposes from Android 12
    // on, so on anything older the toggle would be a switch that cannot do anything and is left
    // out entirely.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        item {
            ToggleRow(
                title = stringResource(R.string.settings_wallpaper_colours),
                subtitle = stringResource(
                    if (state.dynamicColor) R.string.settings_on else R.string.settings_off,
                ),
                checked = state.dynamicColor,
                onToggle = { viewModel.setDynamicColor(it) },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
    // The accent is what wallpaper colours replace, so showing the picker alongside them would
    // offer a choice that changes nothing on screen.
    if (!state.dynamicColor) {
        item {
            AccentPicker(
                selected = state.accentColor,
                customColor = state.accentCustomColor,
                onSelectPreset = { viewModel.setAccentColor(it) },
                onPickCustom = { viewModel.setCustomAccentColor(it) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
    item {
        ThemeModePicker(
            selected = state.themeMode,
            onSelect = { viewModel.setThemeMode(it) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

private fun LazyListScope.calendarsSection(
    state: CalendarsUiState,
    viewModel: CalendarsViewModel,
    expandedCalendarId: Long?,
    onExpand: (Long) -> Unit,
    onAddCalendar: () -> Unit,
    onEditCalendar: (Calendar) -> Unit,
    onDeleteCalendar: (Calendar) -> Unit,
) {
    item {
        Text(
            stringResource(R.string.settings_calendars_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
        )
    }
    items(state.items, key = { it.calendar.id }) { row ->
        CalendarRowCard(
            row = row,
            globalReminderMinutes = state.defaultReminderMinutes,
            expanded = expandedCalendarId == row.calendar.id,
            onExpand = { onExpand(row.calendar.id) },
            onToggleHidden = { viewModel.toggleHidden(row) },
            onToggleHiddenInMonth = { viewModel.toggleHiddenInMonth(row) },
            onEdit = { onEditCalendar(row.calendar) },
            onDelete = { onDeleteCalendar(row.calendar) },
            onSelectReminder = { selection ->
                when (selection) {
                    ReminderSelection.Global -> viewModel.clearCalendarReminder(row.calendar.id)
                    ReminderSelection.None -> viewModel.setCalendarReminder(row.calendar.id, null)
                    is ReminderSelection.Minutes ->
                        viewModel.setCalendarReminder(row.calendar.id, selection.value)
                }
            },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
    item {
        ActionRow(
            title = stringResource(R.string.settings_add_calendar),
            subtitle = stringResource(R.string.settings_kept_on_phone),
            icon = Icons.Outlined.Add,
            enabled = true,
            onClick = onAddCalendar,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
    // Here rather than only inside the dialogs: both of them close before the write comes back, so
    // a failure reported into a dialog is a failure reported to nobody.
    state.createError?.let { error ->
        item {
            Text(
                error.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
    // The only place an unsynced calendar is listed. Without it, a calendar some app created
    // without setting SYNC_EVENTS (the provider defaults it to 0) would be gone with no way back.
    if (state.unsynced.isNotEmpty()) {
        item { SectionHeader(stringResource(R.string.settings_not_synced)) }
        item {
            Text(
                stringResource(R.string.settings_not_synced_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )
        }
        items(state.unsynced, key = { "unsynced-${it.id}" }) { calendar ->
            UnsyncedCalendarRow(
                calendar = calendar,
                onSync = { viewModel.syncCalendar(calendar) },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/**
 * A calendar that is on the phone but not synced to it. Turning sync on is offered and turning it
 * off is not: for a Google or Outlook calendar that makes the account app delete its events from
 * the phone, and that switch belongs to the account app.
 */
@Composable
private fun UnsyncedCalendarRow(
    calendar: Calendar,
    onSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ColorDot(calendar.color)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    calendar.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    accountLabel(calendar),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSync) { Text(stringResource(R.string.settings_sync)) }
        }
    }
}

private fun LazyListScope.remindersSection(
    state: CalendarsUiState,
    viewModel: CalendarsViewModel,
) {
    item {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.settings_default_reminder),
                style = MaterialTheme.typography.bodyMedium,
            )
            ReminderChips(
                selection = state.defaultReminderMinutes
                    ?.let { ReminderSelection.Minutes(it) }
                    ?: ReminderSelection.None,
                // Nothing above the app-wide default to fall back to.
                globalLabel = null,
                onSelect = { selection ->
                    viewModel.setDefaultReminder(
                        (selection as? ReminderSelection.Minutes)?.value,
                    )
                },
            )
        }
    }
    item { ReminderDiagnosticsCard(modifier = Modifier.padding(horizontal = 12.dp)) }
}

@Composable
private fun AboutSection() {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The mark, at the size a launcher icon actually is. About is the one page in the app
        // that is about the app rather than about the calendar, and a version number on its own
        // reads like a diagnostic.
        Image(
            painter = painterResource(R.drawable.ic_foscal_badge),
            contentDescription = null,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .size(64.dp),
        )
        Text(
            stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(R.string.settings_about_sync),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

/**
 * One calendar: visible/hidden, and — when expanded — the reminder new events on it start with.
 *
 * The row used to toggle visibility on tap. That is now the switch's job alone, because a row that
 * both expands and toggles has no way to be tapped for one without doing the other.
 */
@Composable
private fun CalendarRowCard(
    row: CalendarRow,
    globalReminderMinutes: Int?,
    expanded: Boolean,
    onExpand: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleHiddenInMonth: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSelectReminder: (ReminderSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val calendar = row.calendar
    val account = accountLabel(calendar)
    val subtitle = if (row.usesGlobalReminder) {
        account
    } else {
        stringResource(
            R.string.settings_joined,
            account,
            row.reminderOverride?.let { reminderLabel(it).asString() }
                ?: stringResource(R.string.settings_no_reminder),
        )
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ColorDot(calendar.color)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        calendar.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = stringResource(
                        if (expanded) R.string.settings_collapse else R.string.settings_expand,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Switch(checked = !row.isHidden, onCheckedChange = { onToggleHidden() })
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !row.isHidden, onClick = onToggleHiddenInMonth)
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.settings_show_in_month),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                stringResource(R.string.settings_show_in_month_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = !row.isHiddenInMonth,
                            onCheckedChange = { onToggleHiddenInMonth() },
                            // A calendar switched off everywhere is not in Month either, and a
                            // live switch here would claim otherwise.
                            enabled = !row.isHidden,
                        )
                    }
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.settings_calendar_reminder),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    ReminderChips(
                        selection = when {
                            row.usesGlobalReminder -> ReminderSelection.Global
                            row.reminderOverride == null -> ReminderSelection.None
                            else -> ReminderSelection.Minutes(row.reminderOverride)
                        },
                        globalLabel = globalReminderMinutes
                            ?.let {
                                stringResource(
                                    R.string.settings_reminder_default,
                                    reminderLabel(it).asString(),
                                )
                            }
                            ?: stringResource(R.string.settings_reminder_default_none),
                        onSelect = onSelectReminder,
                    )
                    // Only for calendars kept on this phone. One that syncs belongs to the account
                    // it came from, and removing it here would either be undone by the next sync
                    // or pushed to the server as the user deleting it on all their devices.
                    if (calendar.isLocal) {
                        HorizontalDivider(Modifier.padding(top = 6.dp))
                        TextButton(onClick = onEdit) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_calendar_rename))
                        }
                        TextButton(
                            onClick = onDelete,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_calendar_remove))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun accountLabel(calendar: Calendar): String {
    val type = if (calendar.isLocal) {
        stringResource(R.string.settings_account_local)
    } else {
        calendar.accountType
    }
    return stringResource(R.string.settings_joined, calendar.accountName, type)
}

@Composable
internal fun ColorDot(colorArgb: Int) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(Color(colorArgb)),
    )
}

/**
 * Asks before a calendar and everything on it goes.
 *
 * The event count is spelt out because the calendar list gives no sense of how much is on any one
 * of them, and this is the one action in the app that cannot be undone: the provider deletes the
 * events with the calendar, and nothing keeps a copy.
 */
@Composable
private fun DeleteCalendarDialog(
    pending: PendingDelete,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.settings_remove_calendar_title, pending.displayName))
        },
        text = {
            Text(
                if (pending.eventCount == 0) {
                    stringResource(R.string.settings_remove_calendar_empty)
                } else {
                    pluralStringResource(
                        R.plurals.settings_remove_calendar_events,
                        pending.eventCount,
                        pending.eventCount,
                    )
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(R.string.action_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/**
 * Name and colour for a calendar to be created on this device.
 *
 * Two fields and nothing else on purpose. Everything else a calendar row carries — account, sync
 * setting, time zone — has exactly one possible answer for a calendar that lives only here, so
 * asking would turn a two-second action into a form.
 *
 * The note about syncing is there because this is where someone comes looking to add their work
 * calendar, and the honest answer is that no app can create that one for them: it is made on the
 * server, and DAVx5 or the account's own app brings it down.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    initialColor: Int,
    error: UiText?,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit,
) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var color by rememberSaveable(initialColor) { mutableIntStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.settings_calendar_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CalendarColors.presets.forEachIndexed { index, swatch ->
                        ColorSwatch(
                            colorArgb = swatch,
                            name = stringResource(CalendarColors.presetNames[index]),
                            selected = swatch == color,
                            onClick = { color = swatch },
                        )
                    }
                }
                Text(
                    stringResource(R.string.settings_calendar_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (error != null) {
                    Text(
                        error.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, color) },
                enabled = name.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ColorSwatch(colorArgb: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = contrastColor(colorArgb),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeModePicker(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
        ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
        ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_theme),
            style = MaterialTheme.typography.bodyMedium,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = mode == selected,
                    onClick = { onSelect(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) {
                    Text(label)
                }
            }
        }
    }
}

/** Hands the launcher its input and gives back whatever went wrong, or null if nothing did. */
private fun <I> ManagedActivityResultLauncher<I, *>.launchSafely(input: I): Throwable? =
    runCatching { launch(input) }.exceptionOrNull()

/** Which of the transfer dialogs is open, if any. */
private enum class TransferPicker { EXPORT, IMPORT, NEW_CALENDAR }

/**
 * `.ics` import and export, both driven by the Storage Access Framework so the app needs no
 * storage permission and can only touch the one document the user picks.
 */
@Composable
private fun ImportExportSection(
    rows: List<CalendarRow>,
    eventCounts: Map<Long, Int>,
    createdForImport: Long?,
    createError: UiText?,
    transfer: TransferState,
    onLoadCounts: () -> Unit,
    onExport: (Uri, Set<Long>) -> Unit,
    onImport: (Uri, Long) -> Unit,
    onCreateForImport: (String, Int) -> Unit,
    onCreatedConsumed: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val calendars = rows.map { it.calendar }
    var picking by remember { mutableStateOf<TransferPicker?>(null) }
    // Held across the picker: launching a document intent can let the system stop this process,
    // and the callback needs to know what the user chose when it comes back.
    var importTarget by rememberSaveable { mutableStateOf<Long?>(null) }
    var exportSelection by rememberSaveable { mutableStateOf<Set<Long>>(emptySet()) }
    // Both pickers are somebody else's activity, and there is no guarantee the phone has one:
    // stripped ROMs and work profiles ship without a documents provider, and the launcher throws
    // ActivityNotFoundException from a click handler, which takes the whole app down. The rest of
    // the app already answers this by catching around startActivity; these two never did.
    var launchFailed by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(Ics.MIME_TYPE),
    ) { uri -> uri?.let { onExport(it, exportSelection) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val calendarId = importTarget
        if (uri != null && calendarId != null) onImport(uri, calendarId)
        importTarget = null
    }

    // A calendar made from inside the import flow goes straight on to the file picker; the user
    // asked to import into it, not merely to own it.
    LaunchedEffect(createdForImport) {
        val id = createdForImport ?: return@LaunchedEffect
        picking = null
        importTarget = id
        onCreatedConsumed()
        if (importLauncher.launchSafely(IMPORT_MIME_TYPES) != null) {
            launchFailed = true
            importTarget = null
        }
    }

    val exportName = remember { IcsTransfer.defaultExportName() }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionRow(
            title = stringResource(R.string.settings_export_title),
            subtitle = stringResource(R.string.settings_export_subtitle),
            icon = Icons.Outlined.FileUpload,
            enabled = !transfer.busy && calendars.isNotEmpty(),
            onClick = {
                onDismissMessage()
                launchFailed = false
                onLoadCounts()
                picking = TransferPicker.EXPORT
            },
        )
        ActionRow(
            title = stringResource(R.string.settings_import_title),
            subtitle = stringResource(R.string.settings_import_subtitle),
            icon = Icons.Outlined.FileDownload,
            enabled = !transfer.busy,
            onClick = {
                onDismissMessage()
                launchFailed = false
                picking = TransferPicker.IMPORT
            },
        )

        if (transfer.busy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    stringResource(R.string.settings_working),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (launchFailed) {
            Text(
                stringResource(R.string.settings_no_file_app),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        transfer.message?.let { message ->
            Text(
                message.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = if (transfer.failed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    when (picking) {
        TransferPicker.EXPORT -> ExportPickerDialog(
            calendars = calendars,
            counts = eventCounts,
            // Opens on what is visible in the app, which is what the button did unasked before.
            initialSelection = rows.filterNot { it.isHidden }.map { it.calendar.id }.toSet(),
            onDismiss = { picking = null },
            onExport = { ids ->
                picking = null
                exportSelection = ids
                if (exportLauncher.launchSafely(exportName) != null) launchFailed = true
            },
        )

        TransferPicker.IMPORT -> ImportTargetDialog(
            calendars = calendars,
            onDismiss = { picking = null },
            onPick = { id ->
                picking = null
                importTarget = id
                if (importLauncher.launchSafely(IMPORT_MIME_TYPES) != null) {
                    launchFailed = true
                    importTarget = null
                }
            },
            onCreate = { picking = TransferPicker.NEW_CALENDAR },
        )

        TransferPicker.NEW_CALENDAR -> CalendarDialog(
            title = stringResource(R.string.settings_calendar_new),
            confirmLabel = stringResource(R.string.settings_create_and_import),
            initialName = "",
            initialColor = CalendarColors.pick(0),
            error = createError,
            onDismiss = { picking = TransferPicker.IMPORT },
            onConfirm = onCreateForImport,
        )

        null -> Unit
    }
}

/**
 * `.ics` files are routinely served with a generic type — some document providers report
 * `application/octet-stream` for anything they do not recognise — so filtering on `text/calendar`
 * alone greys out the very file the user came to pick.
 */
private val IMPORT_MIME_TYPES = arrayOf(
    Ics.MIME_TYPE,
    "text/x-vcalendar",
    "text/plain",
    "application/octet-stream",
)

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val contentAlpha = if (enabled) 1f else 0.38f
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                )
            }
        }
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Compose's Switch has no haptic of its own, and a toggle is the one control whose
    // entire output is a state the thumb is sitting on top of.
    val haptics = LocalHapticFeedback.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The row is the control and the Switch only shows its state, so TalkBack stops once
                // and reads the title with it.
                .toggleable(value = checked, role = Role.Switch) {
                    haptics.performHapticFeedback(
                        if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                    )
                    onToggle(it)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/** What a reminder chip row can be set to. */
private sealed interface ReminderSelection {
    /** Follow the app-wide default. Only offered on a per-calendar row. */
    data object Global : ReminderSelection

    /** No reminder at all — distinct from [Global] even when the global default is itself none. */
    data object None : ReminderSelection

    data class Minutes(val value: Int) : ReminderSelection
}

private val ReminderPresetMinutes = listOf(5, 15, 30, 60, 1440)

/**
 * The reminder picker shared by the app-wide default and each calendar's override.
 *
 * [globalLabel] non-null adds the leading "follow the default" chip; the app-wide row passes null
 * because there is nothing above it to defer to.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderChips(
    selection: ReminderSelection,
    globalLabel: String?,
    onSelect: (ReminderSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = (selection as? ReminderSelection.Minutes)?.value
    // Fold a custom value in with the presets so it shows as its own selected chip rather than
    // leaving the row looking as though nothing is chosen.
    val options = remember(current) {
        (ReminderPresetMinutes + listOfNotNull(current)).distinct().sorted()
    }
    var picking by rememberSaveable { mutableStateOf(false) }

    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (globalLabel != null) {
            ReminderChip(
                label = globalLabel,
                selected = selection == ReminderSelection.Global,
                onClick = { onSelect(ReminderSelection.Global) },
            )
        }
        ReminderChip(
            label = stringResource(R.string.settings_reminder_none),
            selected = selection == ReminderSelection.None,
            onClick = { onSelect(ReminderSelection.None) },
        )
        options.forEach { minutes ->
            ReminderChip(
                label = reminderLabel(minutes).asString(),
                selected = current == minutes,
                onClick = { onSelect(ReminderSelection.Minutes(minutes)) },
            )
        }
        ReminderChip(
            label = stringResource(R.string.settings_reminder_custom),
            selected = false,
            onClick = { picking = true },
        )
    }

    if (picking) {
        ReminderDurationDialog(
            initialMinutes = current,
            onDismiss = { picking = false },
            onConfirm = { minutes ->
                picking = false
                onSelect(ReminderSelection.Minutes(minutes))
            },
        )
    }
}

@Composable
private fun ReminderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    // A FilterChip, so TalkBack says which one is selected. No tick: the row wraps, and a chip that
    // grows when tapped moves the ones after it.
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}
