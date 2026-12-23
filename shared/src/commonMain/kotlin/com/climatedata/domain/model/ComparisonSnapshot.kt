package com.climatedata.domain.model

import kotlinx.datetime.LocalDate

/** result=null is not yet loaded; loading denotes an active attempt, not a missing value. */
data class ComparisonWindow(val request: WeatherRequest, val result: WeatherLoadResult? = null, val loading: Boolean = false)
/** status=null means not loaded yet, distinct from provider MISSING or PENDING_PUBLICATION. */
data class ComparisonDay(val date: LocalDate?, val weather: DailyWeather?, val status: CellStatus?,
    val error: RetrievalError? = null, val provenance: DataProvenance? = null, val isLoading: Boolean = false)

@ConsistentCopyVisibility
data class ComparisonSnapshot internal constructor(
    val query: ComparisonQuery,
    val plan: ComparisonPlan,
    val windows: List<ComparisonWindow>,
    val isLoading: Boolean,
) {
    /** Catalog spans every window, even empty/all-null series, not just the visible day. */
    val metricDescriptors: List<DailyMetricDescriptor> get() = buildMap<String, DailyMetricDescriptor> {
        for (window in windows) {
            val result = window.result as? WeatherLoadResult.Success ?: continue
            for (descriptor in result.metricDescriptors + result.days.flatMap { it.metrics.entries.map { metric -> metric.descriptor } }) {
                put(descriptor.id, get(descriptor.id)?.reconcile(descriptor) ?: descriptor)
            }
        }
    }.values.sortedBy { it.id }

    val totalWindows: Int get() = windows.size
    val completedWindows: Int get() = windows.count { it.result != null }
    val failedWindows: Int get() = windows.count { it.result is WeatherLoadResult.Failure }
    val hasAvailableData: Boolean get() = windows.any { (it.result as? WeatherLoadResult.Success)?.days?.any { day ->
        day.metrics.entries.any { it.value != DailyMetricValue.Missing && it.value != DailyMetricValue.Uninterpretable }
    } == true }
    val hasIncompleteData: Boolean get() {
        val catalog = metricDescriptors
        return windows.any { entry ->
            when (val result = entry.result) {
                is WeatherLoadResult.Success -> result.unavailable.isNotEmpty() ||
                    result.days.size.toLong() != entry.request.window.endDate.toEpochDays() - entry.request.window.startDate.toEpochDays() + 1 ||
                    result.days.any { day ->
                        val metrics = day.metrics
                        catalog.any { descriptor ->
                            val value = metrics[descriptor.id]?.value
                            value == null || value == DailyMetricValue.Missing || value == DailyMetricValue.Uninterpretable
                        }
                    }
                else -> true
            }
        }
    }
    val isPartial: Boolean get() = hasAvailableData && hasIncompleteData

    /** Lazy per-cell projection: no eager series×day result matrix. */
    fun day(seriesOffset: Int, position: CalendarPosition): ComparisonDay {
        val date = plan.dateAt(seriesOffset, position) ?: return ComparisonDay(null, null, CellStatus.NOT_APPLICABLE)
        val entry = windows.firstOrNull { date >= it.request.window.startDate && date <= it.request.window.endDate }
            ?: return ComparisonDay(date, null, CellStatus.MISSING)
        val result = entry.result ?: return ComparisonDay(date, null, null, isLoading = entry.loading)
        val unavailable = when (result) {
            is WeatherLoadResult.Success -> result.unavailable
            is WeatherLoadResult.Failure -> result.unavailable
            is WeatherLoadResult.Unavailable -> result.windows
        }.firstOrNull { date >= it.window.startDate && date <= it.window.endDate }
        val success = result as? WeatherLoadResult.Success
        val weather = success?.days?.firstOrNull { it.date == date }
        if (unavailable != null) return ComparisonDay(date, weather, unavailable.status, provenance = success?.provenance)
        if (result is WeatherLoadResult.Failure) return ComparisonDay(date, null, CellStatus.FAILED, result.error)
        val status = if (weather == null || weather.metrics.entries.none { it.value != DailyMetricValue.Missing && it.value != DailyMetricValue.Uninterpretable }) CellStatus.MISSING else CellStatus.AVAILABLE
        return ComparisonDay(date, weather, status, provenance = success?.provenance)
    }
}
