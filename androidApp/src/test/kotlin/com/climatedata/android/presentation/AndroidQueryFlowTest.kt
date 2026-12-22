package com.climatedata.android.presentation

import androidx.lifecycle.ViewModelStore
import com.climatedata.android.di.androidModule
import com.climatedata.bootstrap.AppGraph
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.LocationRepository
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import com.climatedata.domain.usecase.GetWeatherComparison
import com.climatedata.domain.usecase.SearchLocations
import com.climatedata.domain.usecase.ValidateComparisonQuery
import io.ktor.client.engine.mock.*
import io.ktor.http.HttpStatusCode
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.koin.dsl.koinApplication
import org.koin.dsl.module

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidQueryFlowTest {
    private val first = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome", "Lombardia", "Italia")
    private val second = Location(2, "Legnano", -12.5, 130.0, "Australia/Darwin", null, "Australia")
    private val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
    private val stores = mutableListOf<ViewModelStore>()
    @BeforeTest fun before() { Dispatchers.setMain(StandardTestDispatcher()) }
    @AfterTest fun after() { stores.forEach { it.clear() }; Dispatchers.resetMain() }
    private fun comparison() = GetWeatherComparison(object : WeatherRepository {
        override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult =
            WeatherLoadResult.Unavailable(listOf(UnavailableWeatherWindow(window, CellStatus.OUT_OF_COVERAGE)))
    })
    private fun model(answer: suspend (String) -> LocationSearchResult = { LocationSearchResult.Success(listOf(first, second)) }): ClimateViewModel {
        val result = ClimateViewModel(SearchLocations(object : LocationRepository { override suspend fun search(name: String) = answer(name) }), ValidateComparisonQuery(clock), comparison())
        ViewModelStore().also { it.put("model", result); stores += it }
        return result
    }
    private fun fill(model: ClimateViewModel, start: String = "2025-08-01", end: String = "2025-08-30", years: String = "20") {
        model.onIntent(ClimateIntent.EditStart(start)); model.onIntent(ClimateIntent.EditEnd(end)); model.onIntent(ClimateIntent.EditYears(years))
    }
    private suspend fun TestScope.select(model: ClimateViewModel, location: Location = first) {
        model.onIntent(ClimateIntent.EditSearch("Legnano")); model.onIntent(ClimateIntent.Search); advanceUntilIdle()
        model.onIntent(ClimateIntent.SelectLocation(location))
    }

    @Test fun initialStateAndReducerArePureAndRejectStaleCompletions() {
        val initial = ClimateUiState()
        val loading = ClimateReducer.reduce(initial, ClimateMessage.SearchStarted(4))
        assertEquals(initial, ClimateUiState())
        assertEquals(LocationSearchStatus.LOADING, loading.searchStatus)
        assertSame(loading, ClimateReducer.reduce(loading, ClimateMessage.SearchFinished(3, LocationSearchResult.Success(listOf(first)))))
        assertSame(initial, ClimateReducer.reduce(initial, ClimateMessage.LocationSelected(first)))
        val supplied = mutableListOf(first)
        val ready = ClimateReducer.reduce(loading, ClimateMessage.SearchFinished(4, LocationSearchResult.Success(supplied)))
        supplied.clear()
        assertEquals(listOf(first), ready.locations)
    }

    @Test fun homonymsRequireExplicitSelectionAndKeepContextAndCoordinates() = runTest {
        val model = model()
        model.onIntent(ClimateIntent.EditSearch("Legnano")); model.onIntent(ClimateIntent.Search)
        assertEquals(LocationSearchStatus.LOADING, model.state.value.searchStatus)
        advanceUntilIdle()
        assertEquals(listOf(first, second), model.state.value.locations)
        assertNull(model.state.value.draft.location)
        fill(model); model.onIntent(ClimateIntent.Submit)
        assertEquals(QueryValidationError.REQUIRED_LOCATION, model.state.value.errors[QueryField.LOCATION])
        model.onIntent(ClimateIntent.SelectLocation(second)); model.onIntent(ClimateIntent.Submit)
        assertEquals(second, model.state.value.submittedQuery?.location)
        assertTrue(model.state.value.errors.isEmpty())
        assertTrue(locationLabel(first).contains("Lombardia"))
        assertEquals("Legnano · Australia", locationLabel(second))
    }

    @Test fun blankEmptyAndNetworkFailuresAreDifferentDurableStates() = runTest {
        var calls = 0
        val model = model { name -> calls++; if (name == "empty") LocationSearchResult.Success(emptyList()) else LocationSearchResult.Failure(LocationSearchError.NETWORK) }
        model.onIntent(ClimateIntent.Search); advanceUntilIdle()
        assertEquals(0, calls)
        assertEquals(LocationSearchError.REQUIRED_NAME, model.state.value.searchError)
        model.onIntent(ClimateIntent.EditSearch("empty")); model.onIntent(ClimateIntent.Search); advanceUntilIdle()
        assertEquals(LocationSearchStatus.EMPTY, model.state.value.searchStatus)
        model.onIntent(ClimateIntent.EditSearch("network")); model.onIntent(ClimateIntent.Search); advanceUntilIdle()
        assertEquals(LocationSearchError.NETWORK, model.state.value.searchError)
        assertEquals(LocationSearchStatus.ERROR, model.state.value.searchStatus)
        assertEquals(2, calls)
    }

    @Test fun allInvalidQueryInputsUseSharedValidationWithFieldMessages() = runTest {
        val model = model(); select(model)
        val cases = listOf(
            Triple("", "2025-08-30", "20") to (QueryField.START_DATE to QueryValidationError.REQUIRED_DATE),
            Triple("2025-02-30", "2025-08-30", "20") to (QueryField.START_DATE to QueryValidationError.INVALID_DATE),
            Triple("2025-08-30", "2025-08-01", "20") to (QueryField.END_DATE to QueryValidationError.INVERTED_INTERVAL),
            Triple("2025-08-01", "2026-01-02", "20") to (QueryField.END_DATE to QueryValidationError.FUTURE_PERIOD),
            Triple("2025-08-01", "2025-08-30", "0") to (QueryField.PRECEDING_YEARS to QueryValidationError.INVALID_HISTORY_LENGTH),
            Triple("2025-08-01", "2025-08-30", "1.5") to (QueryField.PRECEDING_YEARS to QueryValidationError.INVALID_HISTORY_LENGTH))
        for ((input, expected) in cases) {
            fill(model, input.first, input.second, input.third); model.onIntent(ClimateIntent.Submit)
            assertEquals(expected.second, model.state.value.errors[expected.first])
            assertTrue(queryErrorText(expected.second).isNotBlank())
            assertNull(model.state.value.submittedQuery)
        }
        fill(model); model.onIntent(ClimateIntent.Submit)
        assertTrue(model.state.value.errors.isEmpty())
        assertEquals(20, model.state.value.submittedQuery?.precedingYears)
    }

    @Test fun selectedResultsWithMissingOrUnsupportedTimeZonesHaveExplicitErrors() = runTest {
        for (zone in listOf(null, "Not/AZone")) {
            val selected = first.copy(timeZoneId = zone)
            val model = model { LocationSearchResult.Success(listOf(selected)) }
            select(model, selected); fill(model); model.onIntent(ClimateIntent.Submit)
            assertEquals(if (zone == null) QueryValidationError.MISSING_TIME_ZONE else QueryValidationError.UNSUPPORTED_TIME_ZONE, model.state.value.errors[QueryField.LOCATION])
            assertNull(model.state.value.submittedQuery)
        }
    }

    @Test fun editsDoNotRelabelSubmittedQueryAndSearchEditsClearSelection() = runTest {
        val model = model(); select(model); fill(model); model.onIntent(ClimateIntent.Submit)
        val submitted = model.state.value.submittedQuery
        model.onIntent(ClimateIntent.EditYears("2")); model.onIntent(ClimateIntent.EditSearch("Tokyo"))
        assertSame(submitted, model.state.value.submittedQuery)
        assertNull(model.state.value.draft.location)
        assertTrue(model.state.value.locations.isEmpty())
    }

    @Test fun nonCooperativeOldSearchCannotReplaceNewResults() = runTest {
        val model = model { name ->
            if (name == "old") withContext(NonCancellable) { delay(1000); LocationSearchResult.Success(listOf(first)) }
            else LocationSearchResult.Success(listOf(second))
        }
        model.onIntent(ClimateIntent.EditSearch("old")); model.onIntent(ClimateIntent.Search); runCurrent()
        model.onIntent(ClimateIntent.EditSearch("new")); model.onIntent(ClimateIntent.Search); advanceUntilIdle()
        assertEquals(listOf(second), model.state.value.locations)
        assertEquals("new", model.state.value.draft.searchName)
    }

    @Test fun clearingViewModelCancelsSearchWithoutPublishingResults() = runTest {
        var cancelled = false
        val model = model { try { awaitCancellation() } finally { cancelled = true } }
        model.onIntent(ClimateIntent.EditSearch("Legnano")); model.onIntent(ClimateIntent.Search); runCurrent()
        stores.single().clear(); runCurrent()
        assertTrue(cancelled)
        assertTrue(model.state.value.locations.isEmpty())
    }

    @Test fun koinFakeGraphResolvesViewModelWithoutGlobalContainer() = runTest {
        val search = SearchLocations(object : LocationRepository { override suspend fun search(name: String) = LocationSearchResult.Success(listOf(first)) })
        val graph = AppGraph()
        val app = koinApplication { modules(androidModule { graph }, module {
            factory { search }; factory { ValidateComparisonQuery(clock) }; factory { comparison() }
        }) }
        try {
            assertSame(graph, app.koin.get<AppGraph>())
            val model = app.koin.get<ClimateViewModel>()
            select(model); fill(model); model.onIntent(ClimateIntent.Submit)
            assertEquals(first, model.state.value.submittedQuery?.location)
        } finally { app.close() }
        assertTrue(graph.isClosed)
    }

    @Test fun invalidSubmitMakesZeroWeatherHttpRequestsWithRealSharedCases() = runTest {
        var geocoding = 0
        var weather = 0
        val engine = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                if (request.url.host.startsWith("archive")) { weather++; error("Invalid query reached archive") }
                geocoding++
                respond("""{"results":[{"id":1,"name":"Legnano","latitude":45.6,"longitude":8.9,"timezone":"Europe/Rome"}]}""", HttpStatusCode.OK)
            }
        })
        val graph = AppGraph.create(engine, clock, { testScheduler.currentTime })
        try {
            val model = ClimateViewModel(graph.searchLocations, graph.validateComparisonQuery, graph.getWeatherComparison)
            ViewModelStore().also { it.put("model", model); stores += it }
            select(model, first.copy(region = null, country = null))
            fill(model, start = "2025-02-30"); model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
            assertEquals(QueryValidationError.INVALID_DATE, model.state.value.errors[QueryField.START_DATE])
            assertEquals(1, geocoding)
            assertEquals(0, weather)
        } finally { graph.close() }
    }
}
