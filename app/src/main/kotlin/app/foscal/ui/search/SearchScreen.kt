package app.foscal.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.foscal.R
import app.foscal.core.model.Event
import app.foscal.ui.feedback.FeedbackSnackbarHost
import app.foscal.ui.util.displayTitle
import app.foscal.ui.util.Dates
import app.foscal.ui.util.LocalUse24HourClock
import app.foscal.ui.util.currentLocale
import app.foscal.ui.util.localizedPattern
import app.foscal.ui.util.timeFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchRoute(
    onBack: () -> Unit,
    onOpenEventDetail: (eventId: Long, instanceStartMillis: Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val search by viewModel.results.collectAsStateWithLifecycle()
    // Until the search for this query lands, the events are still the previous query's.
    val answered = search.isFor(query)
    val results = search.events
    val zone = viewModel.zone
    val todayFlow = remember(zone) { Dates.todayFlow(zone) }
    val today by todayFlow.collectAsStateWithLifecycle(initialValue = LocalDate.now(zone))
    val listState = rememberLazyListState()
    // Saved, like the list position: opening a result takes this screen out of composition, and coming
    // back used to jump the list to today and open the keyboard over it.
    var positionedQuery by rememberSaveable { mutableStateOf("") }
    var focused by rememberSaveable { mutableStateOf(false) }
    var olderRequestedAt by remember { mutableStateOf<Long?>(null) }
    var newerRequestedAt by remember { mutableStateOf<Long?>(null) }

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (!focused) focusRequester.requestFocus()
        focused = true
    }
    LaunchedEffect(query) {
        if (positionedQuery != query.trim()) positionedQuery = ""
        olderRequestedAt = null
        newerRequestedAt = null
    }
    LaunchedEffect(query, results, answered) {
        val q = query.trim()
        if (answered && q.isNotEmpty() && positionedQuery != q && results.isNotEmpty()) {
            positionedQuery = q
            val now = java.time.Instant.now()
            val index = results.indexOfFirst { !it.start.isBefore(now) }
                .takeIf { it >= 0 } ?: results.lastIndex
            listState.scrollToItem(index.coerceAtLeast(0))
        }
    }
    LaunchedEffect(listState, results.size, query, answered) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull()?.index ?: -1
            val last = visible.lastOrNull()?.index ?: -1
            Triple(first, last, listState.isScrollInProgress)
        }.distinctUntilChanged().collect { (first, last, isScrolling) ->
            if (!answered || query.isBlank() || results.isEmpty()) return@collect
            if (!isScrolling) return@collect
            val firstStart = results.first().start.toEpochMilli()
            val lastStart = results.last().start.toEpochMilli()
            if (first in 0..2 && olderRequestedAt != firstStart) {
                olderRequestedAt = firstStart
                viewModel.loadOlder()
            }
            if (last >= results.lastIndex - 2 && newerRequestedAt != lastStart) {
                newerRequestedAt = lastStart
                viewModel.loadNewer()
            }
        }
    }

    Scaffold(
        snackbarHost = { FeedbackSnackbarHost() },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.action_back),
                        )
                    }
                },
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onQueryChange("") }) {
                                    Icon(
                                        Icons.Outlined.Clear,
                                        contentDescription = stringResource(R.string.search_clear),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Search,
                        ),
                        shape = RoundedCornerShape(28.dp),
                    )
                },
            )
        },
    ) { padding ->
        val q = query.trim()
        when {
            q.isEmpty() -> EmptyState(stringResource(R.string.search_empty_hint), padding)
            // Blank while the first search for a query runs: the hint no longer applies and
            // "no matches" is not known yet.
            results.isEmpty() && !answered -> Box(Modifier.fillMaxSize().padding(padding))
            results.isEmpty() -> EmptyState(stringResource(R.string.search_no_results), padding)
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 12.dp,
                    vertical = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(results, key = { it.id to it.start.toEpochMilli() }) { event ->
                    SearchResultRow(
                        event = event,
                        isToday = event.startLocalDate(zone) == today,
                        today = today,
                        zone = zone,
                        onClick = {
                            keyboard?.hide()
                            onOpenEventDetail(event.id, event.start.toEpochMilli())
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(message: String, padding: androidx.compose.foundation.layout.PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchResultRow(
    event: Event,
    isToday: Boolean,
    today: LocalDate,
    zone: java.time.ZoneId,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(event.color)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                event.displayTitle(),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = buildSubtitle(event, zone, isToday, today, LocalUse24HourClock.current, currentLocale())
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun buildSubtitle(
    event: Event,
    zone: java.time.ZoneId,
    isToday: Boolean,
    today: LocalDate,
    is24Hour: Boolean,
    locale: Locale,
): String {
    val parts = mutableListOf<String>()
    val date = event.startLocalDate(zone)
    val dateText = if (isToday) {
        stringResource(R.string.view_today)
    } else {
        val skeleton = if (date.year != today.year) "EEEMMMdy" else "EEEMMMd"
        date.format(DateTimeFormatter.ofPattern(localizedPattern(skeleton, locale), locale))
    }
    parts += if (event.allDay) {
        stringResource(R.string.search_all_day_on, dateText)
    } else {
        val time = Dates.instantToLocal(event.start, zone).toLocalTime().format(timeFormatter(is24Hour, locale))
        "$dateText · $time"
    }
    if (!event.location.isNullOrBlank()) parts += event.location!!
    return parts.joinToString(" · ")
}
