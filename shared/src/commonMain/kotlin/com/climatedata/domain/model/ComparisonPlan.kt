package com.climatedata.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** Calendar key; February 29 is nominally valid even when absent in one series. */
data class CalendarPosition(val yearOffset: Int, val month: Int, val day: Int) : Comparable<CalendarPosition> {
    init {
        require(yearOffset >= 0)
        require(month in 1..12 && day in 1..nominalMonthLength(month))
    }
    override fun compareTo(other: CalendarPosition): Int =
        compareValuesBy(this, other, CalendarPosition::yearOffset, CalendarPosition::month, CalendarPosition::day)

    internal fun next(): CalendarPosition = when {
        day < nominalMonthLength(month) -> copy(day = day + 1)
        month < 12 -> CalendarPosition(yearOffset, month + 1, 1)
        else -> CalendarPosition(yearOffset + 1, 1, 1)
    }
}

/** Preserves a projected February 29 instead of silently clamping it. */
data class NominalDate(val year: Int, val month: Int, val day: Int) {
    init { require(year in 1..9999); CalendarPosition(0, month, day) }
    fun actualDateOrNull(): LocalDate? =
        if (month == 2 && day == 29 && !isLeapYear(year)) null else LocalDate(year, month, day)
}

@ConsistentCopyVisibility
data class SeriesDescriptor internal constructor(
    val offset: Int,
    val nominalStart: NominalDate,
    val nominalEnd: NominalDate,
) {
    val isReference: Boolean get() = offset == 0
    val startYear: Int get() = nominalStart.year
    val endYear: Int get() = nominalEnd.year

    /** Real inclusive bounds without enumerating the dates (null for a lone impossible leap day). */
    fun actualBoundsOrNull(): ClosedRange<LocalDate>? {
        val first = nominalStart.actualDateOrNull() ?: LocalDate(startYear, 3, 1)
        val last = nominalEnd.actualDateOrNull() ?: LocalDate(endYear, 2, 28)
        return if (first <= last) first..last else null
    }

    /** Inclusive, real dates only; an impossible February 29 endpoint is not replaced. */
    fun dates(): Sequence<LocalDate> = sequence {
        val bounds = actualBoundsOrNull() ?: return@sequence
        val first = bounds.start
        val last = bounds.endInclusive
        var date = first
        while (true) {
            yield(date)
            if (date == last) break
            date = LocalDate.fromEpochDays(date.toEpochDays() + 1)
        }
    }
}

/** No eager series/day matrix. Pages allocate only the explicitly requested items. */
class ComparisonPlan internal constructor(val query: ComparisonQuery) {
    val seriesCount: Int get() = query.precedingYears + 1
    private val first = CalendarPosition(0, query.startDate.month.number, query.startDate.day)
    private val last = CalendarPosition(query.endDate.year - query.startDate.year, query.endDate.month.number, query.endDate.day)

    fun series(offset: Int): SeriesDescriptor {
        require(offset in 0 until seriesCount)
        return SeriesDescriptor(offset,
            NominalDate(query.startDate.year - offset, query.startDate.month.number, query.startDate.day),
            NominalDate(query.endDate.year - offset, query.endDate.month.number, query.endDate.day))
    }

    fun seriesPage(startOffset: Int = 0, limit: Int): List<SeriesDescriptor> {
        require(startOffset in 0..seriesCount && limit > 0)
        return List(minOf(limit, seriesCount - startOffset)) { series(startOffset + it) }
    }

    fun positions(): Sequence<CalendarPosition> = positionsAfter(null)

    /** Cursor-based pagination does not enumerate previous pages again. */
    fun positionPage(after: CalendarPosition? = null, limit: Int): List<CalendarPosition> {
        require(limit > 0)
        return positionsAfter(after).take(limit).toList()
    }

    /** null denotes a nominal day that does not exist in this particular series. */
    fun dateAt(seriesOffset: Int, position: CalendarPosition): LocalDate? {
        require(seriesOffset in 0 until seriesCount)
        require(position in first..last)
        return NominalDate(query.startDate.year - seriesOffset + position.yearOffset,
            position.month, position.day).actualDateOrNull()
    }

    private fun positionsAfter(after: CalendarPosition?): Sequence<CalendarPosition> = sequence {
        require(after == null || after in first..last)
        if (after == last) return@sequence
        var position = after?.next() ?: first
        while (position <= last) {
            if (position.month != 2 || position.day != 29 || hasLeapSeries(position.yearOffset)) yield(position)
            if (position == last) break
            position = position.next()
        }
    }

    private fun hasLeapSeries(yearOffset: Int): Boolean {
        // Stop at the first leap year; at most eight consecutive Gregorian years are needed.
        val newest = query.startDate.year + yearOffset
        return (0 until seriesCount).any { isLeapYear(newest - it) }
    }
}

internal fun isLeapYear(year: Int): Boolean = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
internal fun nominalMonthLength(month: Int): Int = when (month) {
    2 -> 29
    4, 6, 9, 11 -> 30
    else -> 31
}
