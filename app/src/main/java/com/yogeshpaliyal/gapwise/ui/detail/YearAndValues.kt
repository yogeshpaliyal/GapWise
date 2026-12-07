package com.yogeshpaliyal.gapwise.ui.detail

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R
import com.yogeshpaliyal.gapwise.data.EventWithLogs
import com.yogeshpaliyal.gapwise.data.LogEntity
import com.yogeshpaliyal.gapwise.data.VALUE_READING
import com.yogeshpaliyal.gapwise.domain.DAY_MS
import com.yogeshpaliyal.gapwise.domain.RhythmCalculator
import com.yogeshpaliyal.gapwise.domain.TimeText
import com.yogeshpaliyal.gapwise.ui.common.formatValue
import com.yogeshpaliyal.gapwise.ui.theme.CountStyle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private const val WEEKS = 53

/** The last year at a glance: one square per day, filled on days with a log. */
@Composable
fun YearView(logs: List<LogEntity>, color: Color, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val firstDay = java.time.temporal.WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val start = today.with(TemporalAdjusters.previousOrSame(firstDay)).minusWeeks((WEEKS - 1).toLong())
    val marked: Set<LocalDate> = remember(logs) {
        buildSet {
            logs.forEach { log ->
                var d = TimeText.localDate(log.startAt)
                val end = log.endAt?.let { TimeText.localDate(it) } ?: d
                var guard = 0
                while (!d.isAfter(end) && guard++ < 120) { add(d); d = d.plusDays(1) }
            }
        }
    }
    val inYear = marked.count { !it.isBefore(start) && !it.isAfter(today) }
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val separator = MaterialTheme.colorScheme.outline
    val measurer = rememberTextMeasurer()
    val scroll = rememberScrollState()
    // Start at the right edge: this week.
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    val cell = 12.dp
    val gap = 3.dp
    Column(modifier) {
        Text(
            L10n.p(R.plurals.year_days_logged, inYear, inYear),
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
        )
        Spacer(Modifier.height(10.dp))
        Row {
            // Weekday initials, fixed while the weeks scroll.
            Column(Modifier.padding(top = 18.dp, end = 6.dp)) {
                for (d in 0 until 7) {
                    Box(Modifier.height(cell + gap), contentAlignment = Alignment.CenterStart) {
                        Text(
                            firstDay.plus(d.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 10.sp),
                            color = labelColor,
                        )
                    }
                }
            }
          Row(Modifier.horizontalScroll(scroll)) {
            Canvas(
                Modifier
                    .size(width = (cell + gap) * WEEKS, height = (cell + gap) * 7 + 18.dp)
                    .semantics { contentDescription = L10n.p(R.plurals.year_days_logged, inYear, inYear) },
            ) {
                val c = cell.toPx()
                val g = gap.toPx()
                val top = 18.dp.toPx()
                var lastMonth = -1
                for (w in 0 until WEEKS) {
                    val weekStart = start.plusWeeks(w.toLong())
                    if (weekStart.monthValue != lastMonth) {
                        lastMonth = weekStart.monthValue
                        if (w < WEEKS - 2) {
                            drawText(
                                measurer,
                                weekStart.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                topLeft = Offset(w * (c + g), 0f),
                                style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = labelColor),
                            )
                        }
                    }
                    for (d in 0 until 7) {
                        val day = weekStart.plusDays(d.toLong())
                        if (day.isAfter(today)) continue
                        val x = w * (c + g)
                        val y = top + d * (c + g)
                        drawRoundRect(
                            color = if (day in marked) color else empty,
                            topLeft = Offset(x, y),
                            size = Size(c, c),
                            cornerRadius = CornerRadius(c / 3.5f),
                        )
                        // Month boundaries: a thin line in the gap where the next day over
                        // (right: same weekday next week; below: tomorrow) is a new month.
                        val stroke = 1.dp.toPx()
                        val right = day.plusWeeks(1)
                        if (w < WEEKS - 1 && right.monthValue != day.monthValue && !right.isAfter(today)) {
                            drawLine(separator, Offset(x + c + g / 2, y - g / 2), Offset(x + c + g / 2, y + c + g / 2), stroke)
                        }
                        val below = day.plusDays(1)
                        if (d < 6 && below.monthValue != day.monthValue && !below.isAfter(today)) {
                            drawLine(separator, Offset(x - g / 2, y + c + g / 2), Offset(x + c + g / 2, y + c + g / 2), stroke)
                        }
                    }
                }
            }
          }
        }
    }
}

/** What the numbers noted on each log add up to. */
data class ValueStats(
    val reading: Boolean,
    val unit: String?,
    val count: Int,
    val last: Double?,
    /** Amounts: total over the last 12 months, average per log, all-time total. */
    val lastYear: Double = 0.0,
    val average: Double? = null,
    val total: Double = 0.0,
    /** Readings: typical change between logs, and per month. */
    val perGap: Double? = null,
    val perMonth: Double? = null,
)

fun valueStats(item: EventWithLogs, now: Long = System.currentTimeMillis()): ValueStats? {
    val mode = item.event.valueMode ?: return null
    val valued = item.sortedLogs.filter { it.value != null }
    if (valued.isEmpty()) return null
    val unit = item.event.valueUnit
    return if (mode == VALUE_READING) {
        val diffs = valued.zipWithNext { a, b -> b.value!! - a.value!! }.filter { it > 0 }
        val first = valued.first()
        val last = valued.last()
        val days = (last.startAt - first.startAt).toDouble() / DAY_MS
        ValueStats(
            reading = true, unit = unit, count = valued.size, last = last.value,
            perGap = RhythmCalculator.median(diffs),
            perMonth = if (valued.size >= 2 && days >= 14) (last.value!! - first.value!!) / days * 30.44 else null,
        )
    } else {
        val values = valued.map { it.value!! }
        ValueStats(
            reading = false, unit = unit, count = valued.size, last = values.last(),
            lastYear = valued.filter { it.startAt >= now - 365 * DAY_MS }.sumOf { it.value!! },
            average = values.average(),
            total = values.sum(),
        )
    }
}

@Composable
fun ValueStatsView(s: ValueStats) {
    val items: List<Pair<String, String>> = if (s.reading) {
        listOfNotNull(
            s.last?.let { L10n.s(R.string.value_stat_last_reading) to formatValue(it, s.unit) },
            s.perGap?.let { L10n.s(R.string.value_stat_per_gap) to formatValue(it, s.unit) },
            s.perMonth?.let { L10n.s(R.string.value_stat_per_month) to formatValue(it, s.unit) },
        )
    } else {
        listOfNotNull(
            L10n.s(R.string.value_stat_last_year) to formatValue(s.lastYear, s.unit),
            s.average?.let { L10n.s(R.string.value_stat_average) to formatValue(it, s.unit) },
            L10n.s(R.string.value_stat_total) to formatValue(s.total, s.unit),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(value, style = CountStyle.copy(fontSize = 24.sp, lineHeight = 28.sp), maxLines = 1)
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(
            L10n.p(R.plurals.value_stat_count, s.count, s.count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
