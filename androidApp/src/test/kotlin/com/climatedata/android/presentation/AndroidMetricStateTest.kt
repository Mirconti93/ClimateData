package com.climatedata.android.presentation

import androidx.lifecycle.ViewModelStore
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.*
import com.climatedata.domain.usecase.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidMetricStateTest {
    private val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome")
    private val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
    private val stores = mutableListOf<ViewModelStore>()
    private val extra = DailyMetricDescriptor("extra", "mm", DailyMetricKind.NUMBER)
    @BeforeTest fun before() { Dispatchers.setMain(StandardTestDispatcher()) }
    @AfterTest fun after() { stores.forEach { it.clear() }; Dispatchers.resetMain() }

    private fun success(window: WeatherWindow, descriptors: List<DailyMetricDescriptor> = listOf(extra), missing: Boolean = false): WeatherLoadResult.Success =
        WeatherLoadResult.Success((window.startDate.toEpochDays()..window.endDate.toEpochDays()).map { epoch ->
            DailyWeather(LocalDate.fromEpochDays(epoch), 0.0, null, 8.0, 999, DailyMetrics(descriptors.map {
                DailyMetric(it, if (missing) DailyMetricValue.Missing else DailyMetricValue.Number(4.0))
            }))
        }, DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
            GeoCoordinates(45.6, 8.9), GeoCoordinates(45.5, 9.0), "Europe/Rome", clock.now()), metricDescriptors = descriptors)

    private inner class Fixture {
        var searchCalls = 0
        val calls = mutableListOf<WeatherWindow>()
        var answer: suspend (WeatherWindow) -> WeatherLoadResult = { success(it) }
        val model = ClimateViewModel(SearchLocations(object : LocationRepository {
            override suspend fun search(name: String): LocationSearchResult {
                searchCalls++; return LocationSearchResult.Success(listOf(location))
            }
        }), ValidateComparisonQuery(clock), GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
                calls += window; return answer(window)
            }
        }))
        init { stores += ViewModelStore().also { it.put("model", model) } }
        fun fill(year: Int = 2025, years: String = "1") {
            model.onIntent(ClimateIntent.SelectDateRange("$year-08-01", "$year-08-02"))
            model.onIntent(ClimateIntent.EditYears(years))
        }
    }
    private fun TestScope.fixture(): Fixture = Fixture().also {
        it.model.onIntent(ClimateIntent.EditSearch("Legnano")); it.model.onIntent(ClimateIntent.Search); runCurrent()
        it.model.onIntent(ClimateIntent.SelectLocation(location)); it.fill()
    }
    private fun ClimateUiState.ids() = metricCatalog.map { it.id }

    @Test fun defaultsIncludeRequiredMetricsEvenBeforeOrWithoutData() = runTest {
        val f = fixture()
        val expected = listOf(KnownDailyMetrics.mean.id, KnownDailyMetrics.maximum.id, KnownDailyMetrics.minimum.id, KnownDailyMetrics.weather.id)
        assertEquals(expected, f.model.state.value.ids())
        assertEquals(KnownDailyMetrics.mean.id, f.model.state.value.selectedMetricId)
        f.answer = { WeatherLoadResult.Failure(RetrievalError.NETWORK) }
        f.model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        assertEquals(expected, f.model.state.value.ids())
        f.model.onIntent(ClimateIntent.SelectMetric(KnownDailyMetrics.maximum.id))
        assertEquals(KnownDailyMetrics.maximum.id, f.model.state.value.selectedMetricId)
    }

    @Test fun discoversMetricsFromEveryYearIncludingNullAndLateValues() = runTest {
        val f = fixture()
        f.answer = { window ->
            delay(if (window.startDate.year == 2025) 100 else 200)
            success(window, if (window.startDate.year == 2025) emptyList() else listOf(extra), missing = true)
        }
        f.model.onIntent(ClimateIntent.Submit); runCurrent()
        f.model.onIntent(ClimateIntent.SelectMetric(KnownDailyMetrics.maximum.id))
        advanceTimeBy(150); runCurrent()
        assertFalse(extra.id in f.model.state.value.ids())
        val earlier = f.model.state.value
        advanceUntilIdle()
        val state = f.model.state.value
        assertTrue(extra.id in state.ids())
        assertEquals(KnownDailyMetrics.maximum.id, state.selectedMetricId)
        assertFalse(extra.id in earlier.ids())
        assertNull(state.snapshot?.day(0, CalendarPosition(0, 8, 1))?.weather?.metrics?.get(extra.id))
        assertEquals(DailyMetricValue.Missing, state.snapshot?.day(1, CalendarPosition(0, 8, 2))?.weather?.metrics?.get(extra.id)?.value)
    }

    @Test fun selectingMetricDoesNotCallRepositoriesOrChangeQueryPositionOrPage() = runTest {
        val f = fixture(); f.fill(years = "20")
        f.model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        f.model.onIntent(ClimateIntent.NextDay); f.model.onIntent(ClimateIntent.NextYears)
        val before = f.model.state.value
        val calls = f.calls.toList(); val searches = f.searchCalls
        for (metric in before.metricCatalog) f.model.onIntent(ClimateIntent.SelectMetric(metric.id))
        runCurrent()
        val after = f.model.state.value
        assertEquals(extra.id, after.selectedMetricId)
        assertEquals(before.copy(selectedMetricId = extra.id), after)
        assertSame(before.snapshot, after.snapshot)
        assertEquals(calls, f.calls)
        assertEquals(searches, f.searchCalls)
    }

    @Test fun rejectsIdsOutsideCurrentCatalogWithoutChangingState() = runTest {
        val f = fixture()
        val before = f.model.state.value
        for (id in listOf("", "missing", extra.id)) f.model.onIntent(ClimateIntent.SelectMetric(id))
        assertSame(before, f.model.state.value)
        assertTrue(f.calls.isEmpty())
    }

    @Test fun validNewQueryResetsCatalogAndSelectionButInvalidSubmitDoesNot() = runTest {
        val f = fixture(); f.model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        f.model.onIntent(ClimateIntent.SelectMetric(extra.id))
        val before = f.model.state.value
        f.model.onIntent(ClimateIntent.EditYears("0")); f.model.onIntent(ClimateIntent.Submit)
        assertEquals(extra.id, f.model.state.value.selectedMetricId)
        assertEquals(before.metricCatalog, f.model.state.value.metricCatalog)
        assertSame(before.snapshot, f.model.state.value.snapshot)
        val callCount = f.calls.size
        runCurrent(); assertEquals(callCount, f.calls.size)
        f.answer = { delay(100); success(it, emptyList()) }
        f.fill(2022); f.model.onIntent(ClimateIntent.Submit)
        assertEquals(KnownDailyMetrics.mean.id, f.model.state.value.selectedMetricId)
        assertFalse(extra.id in f.model.state.value.ids())
        advanceUntilIdle()
        assertFalse(extra.id in f.model.state.value.ids())
    }

    @Test fun navigationAndRetryKeepSelectionCatalogAndSubmittedParameters() = runTest {
        val f = fixture(); f.fill(years = "20")
        f.answer = { if (it.startDate.year == 2020) WeatherLoadResult.Failure(RetrievalError.NETWORK) else success(it) }
        f.model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        f.model.onIntent(ClimateIntent.SelectMetric(extra.id))
        f.model.onIntent(ClimateIntent.NextYears); f.model.onIntent(ClimateIntent.NextDay)
        val before = f.model.state.value
        assertEquals(20, before.seriesOffset)
        f.model.onIntent(ClimateIntent.EditYears("0"))
        f.answer = { delay(100); success(it, emptyList()) }
        f.model.onIntent(ClimateIntent.Retry); runCurrent()
        assertEquals(extra.id, f.model.state.value.selectedMetricId)
        advanceUntilIdle()
        val after = f.model.state.value
        assertEquals(extra.id, after.selectedMetricId)
        assertEquals(before.metricCatalog, after.metricCatalog)
        assertEquals(before.position, after.position)
        assertEquals(before.seriesOffset, after.seriesOffset)
        assertEquals(before.submittedQuery, after.submittedQuery)
        assertEquals(22, f.calls.size)
        f.model.onIntent(ClimateIntent.PreviousDay); f.model.onIntent(ClimateIntent.PreviousYears)
        assertEquals(extra.id, f.model.state.value.selectedMetricId)
    }

    @Test fun obsoleteCompletionsCannotContaminateNewQueryCatalog() = runTest {
        val f = fixture()
        f.answer = { withContext(NonCancellable) { delay(1000); success(it) } }
        f.model.onIntent(ClimateIntent.Submit); runCurrent()
        val old = f.model.state.value
        val replacement = extra.copy(id = "new_metric", sourceKey = "new_metric")
        f.answer = { delay(10); success(it, listOf(replacement)) }
        f.fill(2022); f.model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val current = f.model.state.value
        assertFalse(extra.id in current.ids())
        assertTrue(replacement.id in current.ids())
        val late = ClimateMessage.ComparisonUpdated(old.comparisonId, requireNotNull(old.snapshot), old.position)
        assertSame(current, ClimateReducer.reduce(current, late))
        assertSame(current, ClimateReducer.reduce(current, late.copy(id = current.comparisonId)))
    }

    @Test fun unionIsStableDeduplicatedAndIndependentOfInputLists() {
        val unknown = extra.copy(unit = null, kind = DailyMetricKind.UNSPECIFIED)
        val z = extra.copy(id = "z_metric", sourceKey = "z_metric")
        val a = extra.copy(id = "a_metric", sourceKey = "a_metric")
        val input = mutableListOf(z, unknown, a)
        val first = mergeMetricCatalog(initialMetricCatalog(), input)
        input.clear()
        val merged = mergeMetricCatalog(first, listOf(extra, a, KnownDailyMetrics.mean))
        assertEquals(initialMetricCatalog().map { it.id } + listOf(a.id, extra.id, z.id), merged.map { it.id })
        assertEquals(extra, merged.first { it.id == extra.id })
        assertEquals(merged, mergeMetricCatalog(merged, emptyList()))
        assertEquals(merged.size, merged.map { it.id }.toSet().size)
        assertEquals(DailyMetricKind.UNSPECIFIED, first.first { it.id == extra.id }.kind)
    }
}
