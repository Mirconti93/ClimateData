package com.climatedata.android.presentation

import com.climatedata.domain.model.*

data class ClimateDraft(val searchName: String = "", val location: Location? = null,
    val startDate: String = "", val endDate: String = "", val precedingYears: String = "20")
enum class LocationSearchStatus { IDLE, LOADING, READY, EMPTY, ERROR }
data class ClimateUiState(val draft: ClimateDraft = ClimateDraft(), val searchId: Long = 0,
    val searchStatus: LocationSearchStatus = LocationSearchStatus.IDLE, val locations: List<Location> = emptyList(),
    val searchError: LocationSearchError? = null, val errors: Map<QueryField, QueryValidationError> = emptyMap(),
    val submittedQuery: ComparisonQuery? = null, val comparisonId: Long = 0,
    val snapshot: ComparisonSnapshot? = null, val comparisonLoading: Boolean = false,
    val position: CalendarPosition? = null, val positionHistory: List<CalendarPosition> = emptyList(), val seriesOffset: Int = 0,
    val metricCatalog: List<DailyMetricDescriptor> = initialMetricCatalog(),
    val selectedMetricId: String = KnownDailyMetrics.mean.id)

sealed interface ClimateIntent {
    data class EditSearch(val text: String) : ClimateIntent
    data object Search : ClimateIntent
    data class SelectLocation(val location: Location) : ClimateIntent
    data class SelectDateRange(val start: String, val end: String) : ClimateIntent
    data class EditStart(val text: String) : ClimateIntent
    data class EditEnd(val text: String) : ClimateIntent
    data class EditYears(val text: String) : ClimateIntent
    data class SelectMetric(val metricId: String) : ClimateIntent
    data object Submit : ClimateIntent
    data object Retry : ClimateIntent
    data object NextDay : ClimateIntent
    data object PreviousDay : ClimateIntent
    data object NextYears : ClimateIntent
    data object PreviousYears : ClimateIntent
}

internal sealed interface ClimateMessage {
    data class SearchEdited(val id: Long, val text: String) : ClimateMessage
    data class SearchStarted(val id: Long) : ClimateMessage
    data class SearchFinished(val id: Long, val result: LocationSearchResult) : ClimateMessage
    data class LocationSelected(val location: Location) : ClimateMessage
    data class DateRangeSelected(val start: String, val end: String) : ClimateMessage
    data class StartEdited(val text: String) : ClimateMessage
    data class EndEdited(val text: String) : ClimateMessage
    data class YearsEdited(val text: String) : ClimateMessage
    data class MetricSelected(val metricId: String) : ClimateMessage
    data class Validated(val result: QueryValidationResult) : ClimateMessage
    data class ComparisonStarted(val id: Long, val query: ComparisonQuery, val retry: Boolean) : ClimateMessage
    data class ComparisonUpdated(val id: Long, val snapshot: ComparisonSnapshot, val firstPosition: CalendarPosition?) : ClimateMessage
    data class PositionChanged(val position: CalendarPosition, val history: List<CalendarPosition>) : ClimateMessage
    data class SeriesChanged(val offset: Int) : ClimateMessage
}

internal object ClimateReducer {
    fun reduce(state: ClimateUiState, message: ClimateMessage): ClimateUiState = when (message) {
        is ClimateMessage.SearchEdited -> state.copy(draft = state.draft.copy(searchName = message.text, location = null),
            searchId = message.id, searchStatus = LocationSearchStatus.IDLE, locations = emptyList(), searchError = null,
            errors = state.errors - QueryField.LOCATION)
        is ClimateMessage.SearchStarted -> state.copy(draft = state.draft.copy(location = null), searchId = message.id,
            searchStatus = LocationSearchStatus.LOADING, searchError = null, locations = emptyList())
        is ClimateMessage.SearchFinished -> if (message.id != state.searchId) state else when (val result = message.result) {
            is LocationSearchResult.Success -> state.copy(locations = result.locations.toList(), searchError = null,
                searchStatus = if (result.locations.isEmpty()) LocationSearchStatus.EMPTY else LocationSearchStatus.READY)
            is LocationSearchResult.Failure -> state.copy(locations = emptyList(), searchStatus = LocationSearchStatus.ERROR, searchError = result.error)
        }
        is ClimateMessage.LocationSelected -> if (message.location !in state.locations) state else
            state.copy(draft = state.draft.copy(location = message.location), errors = state.errors - QueryField.LOCATION)
        is ClimateMessage.DateRangeSelected -> state.copy(
            draft = state.draft.copy(startDate = message.start, endDate = message.end),
            errors = state.errors - QueryField.START_DATE - QueryField.END_DATE)
        is ClimateMessage.StartEdited -> state.copy(draft = state.draft.copy(startDate = message.text), errors = state.errors - QueryField.START_DATE)
        is ClimateMessage.EndEdited -> state.copy(draft = state.draft.copy(endDate = message.text), errors = state.errors - QueryField.END_DATE)
        is ClimateMessage.YearsEdited -> state.copy(draft = state.draft.copy(precedingYears = message.text), errors = state.errors - QueryField.PRECEDING_YEARS)
        is ClimateMessage.MetricSelected -> if (state.metricCatalog.none { it.id == message.metricId }) state
            else state.copy(selectedMetricId = message.metricId)
        is ClimateMessage.Validated -> when (val result = message.result) {
            is QueryValidationResult.Valid -> state.copy(errors = emptyMap())
            is QueryValidationResult.Invalid -> state.copy(errors = result.errors.toMap())
        }
        is ClimateMessage.ComparisonStarted -> if (message.retry) state.copy(comparisonId = message.id, comparisonLoading = true)
            else state.copy(errors = emptyMap(), submittedQuery = message.query, comparisonId = message.id,
                comparisonLoading = true, snapshot = null, position = null, positionHistory = emptyList(), seriesOffset = 0,
                metricCatalog = initialMetricCatalog(), selectedMetricId = KnownDailyMetrics.mean.id)
        is ClimateMessage.ComparisonUpdated -> if (message.id != state.comparisonId || message.snapshot.query != state.submittedQuery) state
            else state.copy(snapshot = message.snapshot, comparisonLoading = message.snapshot.isLoading,
                position = state.position ?: message.firstPosition,
                metricCatalog = mergeMetricCatalog(state.metricCatalog, message.snapshot.metricDescriptors))
        is ClimateMessage.PositionChanged -> state.copy(position = message.position, positionHistory = message.history.toList())
        is ClimateMessage.SeriesChanged -> state.copy(seriesOffset = message.offset)
    }
}
