package app.foscal.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.foscal.R
import app.foscal.core.model.Event

/**
 * The title to show. An event may arrive from a server without one, and it is stored that way, so
 * the stand-in is chosen here in the user's language and never written back.
 */
@Composable
fun Event.displayTitle(): String = title.ifBlank { stringResource(R.string.event_untitled) }
