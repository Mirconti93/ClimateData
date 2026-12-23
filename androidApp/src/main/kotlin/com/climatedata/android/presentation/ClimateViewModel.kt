package com.climatedata.android.presentation

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.climatedata.domain.model.*
import com.climatedata.domain.usecase.GetWeatherComparison
import com.climatedata.domain.usecase.SearchLocations
import com.climatedata.domain.usecase.ValidateComparisonQuery
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ClimateViewModel(private val searchLocations: SearchLocations, private val validateQuery: ValidateComparisonQuery,
    private val comparison: GetWeatherComparison) : ViewModel() {
    private val mutableState = MutableStateFlow(ClimateUiState())
    val state: StateFlow<ClimateUiState> = mutableState.asStateFlow()
    private var sequence = 0L
    private var searchJob: Job? = null
    private var comparisonSequence = 0L
    private var comparisonJob: Job? = null
    private fun compare(query: ComparisonQuery, previous: ComparisonSnapshot? = null) {
        comparisonJob?.cancel()
        val id = ++comparisonSequence
        dispatch(ClimateMessage.ComparisonStarted(id, query, previous != null))
        comparisonJob = viewModelScope.launch {
            val update: suspend (ComparisonSnapshot) -> Unit = { snapshot ->
                currentCoroutineContext().ensureActive()
                dispatch(ClimateMessage.ComparisonUpdated(id, snapshot, snapshot.plan.positionPage(limit = 1).firstOrNull()))
            }
            if (previous == null) comparison.execute(query, update) else comparison.retry(previous, update)
        }
    }
    private fun dispatch(message: ClimateMessage) { mutableState.value = ClimateReducer.reduce(mutableState.value, message) }

    @MainThread
    fun onIntent(intent: ClimateIntent) {
        when (intent) {
            is ClimateIntent.EditSearch -> {
                searchJob?.cancel()
                dispatch(ClimateMessage.SearchEdited(++sequence, intent.text))
            }
            ClimateIntent.Search -> {
                searchJob?.cancel()
                val id = ++sequence
                val name = state.value.draft.searchName
                dispatch(ClimateMessage.SearchStarted(id))
                searchJob = viewModelScope.launch {
                    val result = searchLocations.execute(name)
                    currentCoroutineContext().ensureActive()
                    dispatch(ClimateMessage.SearchFinished(id, result))
                }
            }
            is ClimateIntent.SelectLocation -> dispatch(ClimateMessage.LocationSelected(intent.location))
            is ClimateIntent.SelectDateRange -> dispatch(ClimateMessage.DateRangeSelected(intent.start, intent.end))
            is ClimateIntent.EditStart -> dispatch(ClimateMessage.StartEdited(intent.text))
            is ClimateIntent.EditEnd -> dispatch(ClimateMessage.EndEdited(intent.text))
            is ClimateIntent.EditYears -> dispatch(ClimateMessage.YearsEdited(intent.text))
            is ClimateIntent.SelectMetric -> dispatch(ClimateMessage.MetricSelected(intent.metricId))
            ClimateIntent.Submit -> {
                val draft = state.value.draft
                val result = validateQuery.execute(ComparisonQueryInput(draft.location, draft.startDate, draft.endDate, draft.precedingYears))
                if (result is QueryValidationResult.Valid) compare(result.query)
                else dispatch(ClimateMessage.Validated(result))
            }
            ClimateIntent.Retry -> state.value.snapshot?.let { previous ->
                if (!state.value.comparisonLoading && previous.windows.any { it.result == null || it.result is WeatherLoadResult.Failure }) compare(previous.query, previous)
            }
            ClimateIntent.NextDay -> {
                val state = state.value
                val position = state.position
                if (position != null) state.snapshot?.plan?.positionPage(position, 1)?.firstOrNull()?.let {
                    dispatch(ClimateMessage.PositionChanged(it, state.positionHistory + position))
                }
            }
            ClimateIntent.PreviousDay -> {
                val history = state.value.positionHistory
                history.lastOrNull()?.let { dispatch(ClimateMessage.PositionChanged(it, history.dropLast(1))) }
            }
            ClimateIntent.NextYears -> state.value.snapshot?.let {
                val next = state.value.seriesOffset + SERIES_PAGE_SIZE
                if (next < it.plan.seriesCount) dispatch(ClimateMessage.SeriesChanged(next))
            }
            ClimateIntent.PreviousYears -> dispatch(ClimateMessage.SeriesChanged((state.value.seriesOffset - SERIES_PAGE_SIZE).coerceAtLeast(0)))
        }
    }
}
