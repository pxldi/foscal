package app.foscal.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.foscal.core.ui.theme.onTodayDiscColor
import app.foscal.core.ui.theme.todayDiscColor

/** The square that says which calendar something belongs to, the same one in every list. */
@Composable
fun ColorMark(color: Int, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(color)),
    )
}

/**
 * [ColorMark] next to a line of text in [style]. The box is as tall as the line, so the mark stays
 * level with the first line at any font size.
 */
@Composable
fun RowScope.ColorMarkBeside(color: Int, style: TextStyle) {
    val lineHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
    Box(Modifier.align(Alignment.Top).size(width = 10.dp, height = lineHeight), Alignment.Center) {
        ColorMark(color)
    }
}

/** A title with one optional quieter line under it: the text part of every event row. */
@Composable
fun EventText(title: String, detail: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!detail.isNullOrBlank()) {
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Width of the widest of [labels], so a column of them lines up and none is cut off. */
@Composable
fun widestLabel(labels: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, measurer, style, density) {
        val widest = labels.distinct().maxOfOrNull { measurer.measure(it, style, maxLines = 1).size.width } ?: 0
        with(density) { widest.toDp() }
    }
}

/** A day number, on the amber disc when it is today. Grows with the font. */
@Composable
fun DayNumber(day: Int, isToday: Boolean, style: TextStyle, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(maxOf(32.dp, with(LocalDensity.current) { 30.sp.toDp() }))
            .clip(CircleShape)
            .background(if (isToday) todayDiscColor() else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.toString(),
            style = style,
            color = if (isToday) onTodayDiscColor() else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
