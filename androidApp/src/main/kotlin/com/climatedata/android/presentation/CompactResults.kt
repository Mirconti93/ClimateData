package com.climatedata.android.presentation

import com.climatedata.domain.model.*
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal fun resultDate(text: String, locale: Locale = Locale.getDefault()): String =
    LocalDate.parse(text).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

internal fun seriesPageLabel(offset: Int, total: Int): String {
    require(total >= 0 && offset >= 0 && (total == 0 && offset == 0 || offset < total))
    return if (total == 0) "Nessuna serie" else "Serie ${offset + 1}-${offset + minOf(SERIES_PAGE_SIZE, total - offset)} di $total"
}

internal data class CompactRow(val date: String, val value: String, val reference: Boolean, val accessible: String)

internal fun compactResultRow(snapshot: ComparisonSnapshot, series: SeriesDescriptor, position: CalendarPosition,
    metric: DailyMetricDescriptor, locale: Locale = Locale.getDefault()): CompactRow {
    val day = snapshot.day(series.offset, position)
    val old = comparisonRowText(snapshot, series, position, metric)
    val date = day.date?.let { resultDate(it.toString(), locale) }
        ?: "${position.day}/${position.month}/${series.startYear + position.yearOffset} · giorno non applicabile (data nominale)"
    val rawValue = day.weather?.metrics?.get(metric.id)?.value
    val normal = day.status == CellStatus.AVAILABLE || day.status == CellStatus.MISSING
    val value = if (normal && rawValue is DailyMetricValue.Number) {
        val number = NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false; minimumFractionDigits = 1; maximumFractionDigits = 340
        }.format(rawValue.value)
        "$number ${metric.unit ?: "(unità non specificata)"}"
    } else old[2].removePrefix("${metricLabel(metric)}: ")
    return CompactRow(date, value, series.isReference,
        "${old[0]}, $date, ${metricLabel(metric)}, $value")
}

/** A vector icon rather than a font glyph; no new icon-library dependency. */
internal val PageChevron = ImageVector.Builder("PageChevron", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(8f, 4f); lineTo(16f, 12f); lineTo(8f, 20f); lineTo(6.6f, 18.6f)
        lineTo(13.2f, 12f); lineTo(6.6f, 5.4f); close()
    }
}.build()
