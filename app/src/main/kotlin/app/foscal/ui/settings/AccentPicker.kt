package app.foscal.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.foscal.R
import app.foscal.core.model.AccentColor
import app.foscal.core.ui.theme.LocalIsDarkTheme
import app.foscal.core.ui.theme.tokens
import app.foscal.ui.contrastColor

/**
 * Accent selector shared by Settings and onboarding: the three presets plus a "Custom" swatch that
 * opens a color picker. Selecting a preset calls [onSelectPreset]; confirming the picker calls
 * [onPickCustom] with the chosen ARGB.
 */
@Composable
fun AccentPicker(
    selected: AccentColor,
    customColor: Int,
    onSelectPreset: (AccentColor) -> Unit,
    onPickCustom: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // Null where the surrounding card already names the setting, so it isn't labelled twice.
    label: String? = stringResource(R.string.settings_accent_colour),
) {
    val dark = LocalIsDarkTheme.current
    var showPicker by remember { mutableStateOf(false) }
    val presets = listOf(
        AccentColor.COBALT to stringResource(R.string.settings_accent_cobalt),
        AccentColor.VIOLET to stringResource(R.string.settings_accent_violet),
        AccentColor.FOREST to stringResource(R.string.settings_accent_forest),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (label != null) Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (accent, label) ->
                val tokens = accent.tokens()
                AccentSwatch(
                    color = if (dark) tokens.primaryDark else tokens.primaryLight,
                    label = label,
                    selected = accent == selected,
                    onClick = { onSelectPreset(accent) },
                )
            }
            AccentSwatch(
                color = Color(customColor),
                label = stringResource(R.string.settings_accent_custom),
                selected = selected == AccentColor.CUSTOM,
                icon = Icons.Outlined.Colorize,
                onClick = { showPicker = true },
            )
        }
    }

    if (showPicker) {
        ColorPickerDialog(
            initialColor = customColor,
            onDismiss = { showPicker = false },
            onConfirm = {
                showPicker = false
                onPickCustom(it)
            },
        )
    }
}

@Composable
private fun AccentSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    Column(
        modifier = Modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .width(64.dp)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val mark = if (selected) Icons.Filled.Check else icon
            if (mark != null) {
                Icon(
                    mark,
                    contentDescription = null,
                    tint = contrastColor(color.toArgb()),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
        )
    }
}
