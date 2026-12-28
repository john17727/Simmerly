package dev.juanrincon.opensimmer.recipes.presentation.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.core.presentation.longMonthDayLabel
import dev.juanrincon.opensimmer.core.presentation.monthYearLabel
import dev.juanrincon.opensimmer.core.presentation.narrowName
import dev.juanrincon.opensimmer.mealplan.presentation.monthGridStart
import dev.juanrincon.opensimmer.mealplan.presentation.plusDays
import dev.juanrincon.opensimmer.mealplan.presentation.shiftMonths
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import opensimmer.shared.generated.resources.Res
import opensimmer.shared.generated.resources.share_next_month
import opensimmer.shared.generated.resources.share_previous_month

/**
 * A small month for a dropdown under a button, where one click picks the day. Days before
 * [earliest] can't be picked. Material's date picker is too wide for this and has its own header.
 */
@Composable
internal fun DayPicker(
    selected: LocalDate,
    earliest: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    daySize: Dp = 40.dp,
) {
    val scheme = MaterialTheme.colorScheme
    var month by remember { mutableStateOf(LocalDate(selected.year, selected.month, 1)) }
    val start = month.monthGridStart(DayOfWeek.SUNDAY)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                month.monthYearLabel(),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
            IconButton(
                onClick = { month = month.shiftMonths(-1) },
                enabled = month > earliest,
                modifier = Modifier.size(daySize),
            ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = stringResource(Res.string.share_previous_month)) }
            IconButton(onClick = { month = month.shiftMonths(1) }, modifier = Modifier.size(daySize)) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = stringResource(Res.string.share_next_month))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics { }) {
            for (weekday in 0 until 7) {
                Text(
                    start.plusDays(weekday).dayOfWeek.narrowName(),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth()) {
                for (weekday in 0 until 7) {
                    val day = start.plusDays(week * 7 + weekday)
                    Box(Modifier.weight(1f).size(daySize), contentAlignment = Alignment.Center) {
                        if (day.month == month.month) Day(day, day == selected, day >= earliest, daySize) { onPick(day) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Day(day: LocalDate, isSelected: Boolean, enabled: Boolean, size: Dp, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isSelected) scheme.primary else Color.Transparent)
            .selectable(selected = isSelected, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = day.longMonthDayLabel() },
    ) {
        Text(
            day.day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isSelected -> scheme.onPrimary
                enabled -> scheme.onSurface
                else -> scheme.onSurface.copy(alpha = 0.38f)
            },
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}
