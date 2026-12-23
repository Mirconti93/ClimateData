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
class AndroidComparisonFlowTest {
    private val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome", "Lombardia", "Italia")
    private val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
    private val stores = mutableListOf<ViewModelStore>()
    @BeforeTest fun before() { Dispatchers.setMain(StandardTestDispatcher()) }
    @AfterTest fun after() { stores.forEach { it.clear() }; Dispatchers.resetMain() }
    private fun success(location: Location, window: WeatherWindow): WeatherLoadResult.Success = WeatherLoadResult.Success(
        (window.startDate.toEpochDays()..window.endDate.toEpochDays()).map { DailyWeather(LocalDate.fromEpochDays(it), 0.0, 2.5, 8.0, 999) },
        DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS, GeoCoordinates(location.latitude, location.longitude), GeoCoordinates(45.5, 9.0), requireNotNull(location.timeZoneId), clock.now()))
    private inner class Fake : WeatherRepository {
        val calls = mutableListOf<WeatherRequest>()
        var active = 0
        var answer: suspend (Location, WeatherWindow) -> WeatherLoadResult = { l, w -> success(l, w) }
        override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
            calls += WeatherRequest(location, window); active++
            return try { answer(location, window) } finally { active-- }
        }
    }
    private suspend fun TestScope.model(repository: Fake): ClimateViewModel {
        val search = SearchLocations(object : LocationRepository { override suspend fun search(name: String) = LocationSearchResult.Success(listOf(location)) })
        val model = ClimateViewModel(search, ValidateComparisonQuery(clock), GetWeatherComparison(repository))
        ViewModelStore().also { it.put("model", model); stores += it }
        model.onIntent(ClimateIntent.EditSearch("Legnano")); model.onIntent(ClimateIntent.Search); runCurrent()
        model.onIntent(ClimateIntent.SelectLocation(location))
        fill(model)
        return model
    }
    private fun fill(model: ClimateViewModel, start: String = "2025-08-01", end: String = "2025-08-02", n: String = "1") {
        model.onIntent(ClimateIntent.EditStart(start)); model.onIntent(ClimateIntent.EditEnd(end)); model.onIntent(ClimateIntent.EditYears(n))
    }

    @Test fun submitPublishesProgressAndKeepsResultsBoundToOriginalQuery() = runTest {
        val repo = Fake().apply { answer = { l, w -> delay(100); success(l, w) } }
        val model = model(repo)
        model.onIntent(ClimateIntent.Submit)
        assertTrue(model.state.value.comparisonLoading)
        runCurrent()
        assertNotNull(model.state.value.snapshot)
        val submitted = model.state.value.submittedQuery
        model.onIntent(ClimateIntent.EditYears("2")); advanceUntilIdle()
        assertEquals(submitted, model.state.value.snapshot?.query)
        assertEquals("2", model.state.value.draft.precedingYears)
        assertFalse(model.state.value.comparisonLoading)
        val snapshot = requireNotNull(model.state.value.snapshot)
        val position = requireNotNull(model.state.value.position)
        val text = comparisonRowText(snapshot, snapshot.plan.series(0), position).joinToString()
        assertTrue(text.contains("Riferimento 2025")); assertTrue(text.contains("Temperatura media: 2.5 °C"))
        assertTrue(comparisonRowText(snapshot, snapshot.plan.series(0), position, KnownDailyMetrics.weather).joinToString().contains("Meteo: sconosciuta"))
        assertFalse(text.contains("Temperatura minima:")); assertFalse(text.contains("Temperatura massima:")); assertFalse(text.contains("Meteo:"))
    }

    @Test fun partialRetryUsesOriginalQueryAndOnlyFailedWindows() = runTest {
        val repo = Fake().apply { answer = { l, w -> if (w.startDate.year == 2024) WeatherLoadResult.Failure(RetrievalError.NETWORK) else success(l, w) } }
        val model = model(repo); model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val old = requireNotNull(model.state.value.snapshot)
        assertTrue(old.isPartial); assertEquals(1, old.failedWindows)
        model.onIntent(ClimateIntent.EditSearch("Tokyo")); model.onIntent(ClimateIntent.EditYears("0"))
        repo.answer = { l, w -> success(l, w) }
        model.onIntent(ClimateIntent.Retry); advanceUntilIdle()
        assertEquals(3, repo.calls.size)
        assertEquals(2024, repo.calls.last().window.startDate.year)
        assertEquals(old.query, model.state.value.submittedQuery)
        assertEquals(location, repo.calls.last().location)
        assertEquals(0, model.state.value.snapshot?.failedWindows)
        assertEquals(1, old.failedWindows)
        assertEquals("Tokyo", model.state.value.draft.searchName)
    }

    @Test fun newSubmitAndReducerRejectOldCompletionsIncludingCancelledRequests() = runTest {
        val repo = Fake().apply { answer = { l, w -> if (w.startDate.year >= 2024) withContext(NonCancellable) { delay(1000); success(l, w) } else { delay(10); success(l, w) } } }
        val model = model(repo); model.onIntent(ClimateIntent.Submit); runCurrent()
        val old = model.state.value
        fill(model, "2022-01-01", "2022-01-02"); model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val current = model.state.value
        assertEquals(2022, current.snapshot?.query?.startDate?.year)
        val late = ClimateMessage.ComparisonUpdated(old.comparisonId, requireNotNull(old.snapshot), old.position)
        assertSame(current, ClimateReducer.reduce(current, late))
        assertSame(current, ClimateReducer.reduce(current, late.copy(id = current.comparisonId)))
        assertFalse(current.comparisonLoading)
    }

    @Test fun navigationUsesSharedCalendarAndVisitsEveryYearWithoutHttpReload() = runTest {
        val repo = Fake(); val model = model(repo); fill(model, n = "20")
        model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val calls = repo.calls.size
        assertEquals(21, model.state.value.snapshot?.plan?.seriesCount)
        model.onIntent(ClimateIntent.NextYears); assertEquals(20, model.state.value.seriesOffset)
        model.onIntent(ClimateIntent.NextYears); assertEquals(20, model.state.value.seriesOffset)
        model.onIntent(ClimateIntent.PreviousYears); assertEquals(0, model.state.value.seriesOffset)
        model.onIntent(ClimateIntent.NextDay); assertEquals(CalendarPosition(0, 8, 2), model.state.value.position)
        model.onIntent(ClimateIntent.NextDay); assertEquals(CalendarPosition(0, 8, 2), model.state.value.position)
        model.onIntent(ClimateIntent.PreviousDay); assertEquals(CalendarPosition(0, 8, 1), model.state.value.position)
        assertEquals(calls, repo.calls.size)
    }

    @Test fun unavailableMissingZeroAndUnknownAreNotConflated() = runTest {
        val repo = Fake().apply { answer = { l, w -> success(l, w).copy(days = listOf(DailyWeather(w.startDate, 0.0, null, 8.0, 999)), unavailable = listOf(UnavailableWeatherWindow(WeatherWindow(w.endDate, w.endDate), CellStatus.PENDING_PUBLICATION))) } }
        val model = model(repo); model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val snapshot = requireNotNull(model.state.value.snapshot)
        val first = comparisonRowText(snapshot, snapshot.plan.series(0), CalendarPosition(0, 8, 1)).joinToString()
        assertTrue(first.contains("Temperatura media: non disponibile"))
        assertTrue(comparisonRowText(snapshot, snapshot.plan.series(0), CalendarPosition(0, 8, 1), KnownDailyMetrics.minimum).joinToString().contains("Temperatura minima: 0.0 °C"))
        assertTrue(comparisonRowText(snapshot, snapshot.plan.series(0), CalendarPosition(0, 8, 1), KnownDailyMetrics.weather).joinToString().contains("sconosciuta"))
        val second = comparisonRowText(snapshot, snapshot.plan.series(0), CalendarPosition(0, 8, 2)).joinToString()
        assertTrue(second.contains("possibile ritardo di pubblicazione"))
        assertTrue(first.contains("griglia: 45.5, 9.0"))
    }

    @Test fun leapDayAndOutOfCoverageAreTextualAndKeepReferenceLabels() = runTest {
        val repo = Fake(); val model = model(repo); fill(model, "2024-02-29", "2024-02-29")
        model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val snapshot = requireNotNull(model.state.value.snapshot)
        assertEquals(1, repo.calls.size)
        assertTrue(comparisonRowText(snapshot, snapshot.plan.series(1), CalendarPosition(0, 2, 29)).joinToString().contains("Giorno non applicabile"))
        repo.answer = { _, w -> WeatherLoadResult.Unavailable(listOf(UnavailableWeatherWindow(w, CellStatus.OUT_OF_COVERAGE))) }
        fill(model, "1939-08-01", "1939-08-02"); model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val outside = requireNotNull(model.state.value.snapshot)
        assertTrue(comparisonRowText(outside, outside.plan.series(0), CalendarPosition(0, 8, 1)).joinToString().contains("Fuori copertura ERA5"))
    }

    @Test fun allErrorsRemainTypedAndNoRetryRunsWhileLoading() = runTest {
        val repo = Fake().apply { answer = { _, w -> delay(100); WeatherLoadResult.Failure(RetrievalError.entries[(2025 - w.startDate.year) % RetrievalError.entries.size]) } }
        val model = model(repo); fill(model, n = "5"); model.onIntent(ClimateIntent.Submit); runCurrent()
        val id = model.state.value.comparisonId
        model.onIntent(ClimateIntent.Retry); assertEquals(id, model.state.value.comparisonId)
        advanceUntilIdle()
        val snapshot = requireNotNull(model.state.value.snapshot)
        assertEquals(RetrievalError.entries.toSet(), snapshot.windows.map { (it.result as WeatherLoadResult.Failure).error }.toSet())
        assertTrue(retrievalErrorText(RetrievalError.RATE_LIMITED).contains("limite temporaneo"))
        assertFalse(model.state.value.comparisonLoading)
    }

    @Test fun clearingViewModelCancelsComparisonWithoutPublishingAfterClear() = runTest {
        val repo = Fake().apply { answer = { _, _ -> awaitCancellation() } }
        val model = model(repo); model.onIntent(ClimateIntent.Submit); runCurrent()
        val before = model.state.value
        assertEquals(2, repo.active)
        stores.single().clear(); runCurrent()
        assertEquals(0, repo.active)
        assertSame(before, model.state.value)
    }

    @Test fun additionalMetricsRenderTypedValuesUnitsAndExplicitMissingStates() {
        val date = LocalDate(2025, 8, 1)
        val cases = listOf(
            Triple(DailyMetricDescriptor("rain", "mm", DailyMetricKind.NUMBER), DailyMetricValue.Number(0.0), "0.0 mm"),
            Triple(DailyMetricDescriptor("label", null, DailyMetricKind.TEXT), DailyMetricValue.Text("value"), "value (unità non specificata)"),
            Triple(DailyMetricDescriptor("code", "code", DailyMetricKind.CODE), DailyMetricValue.Code(7), "7 code"),
            Triple(DailyMetricDescriptor("time", "iso8601", DailyMetricKind.LOCAL_DATE_TIME), DailyMetricValue.DateTime(kotlinx.datetime.LocalDateTime(2025, 8, 1, 6, 0)), "2025-08-01T06:00 iso8601"),
        )
        for ((descriptor, value, expected) in cases) {
            val day = DailyWeather(date, null, null, null, null, DailyMetrics(listOf(DailyMetric(descriptor, value))))
            assertEquals(expected, metricValueText(descriptor, day))
            assertEquals(descriptor.sourceKey, metricLabel(descriptor))
            assertEquals("non disponibile", metricValueText(descriptor, null))
            assertEquals("dato non interpretabile", metricValueText(descriptor, day.copy(additionalMetrics = DailyMetrics(listOf(DailyMetric(descriptor, DailyMetricValue.Uninterpretable))))))
        }
    }

    @Test fun selectedMetricRowsNeverContainOtherMeasurements() = runTest {
        val repo = Fake(); val model = model(repo)
        model.onIntent(ClimateIntent.Submit); advanceUntilIdle()
        val snapshot = requireNotNull(model.state.value.snapshot)
        for (metric in initialMetricCatalog()) {
            val lines = comparisonRowText(snapshot, snapshot.plan.series(0), CalendarPosition(0, 8, 1), metric)
            assertTrue(lines[2].startsWith("${metricLabel(metric)}:"))
            for (other in initialMetricCatalog().filter { it.id != metric.id }) {
                assertFalse(lines.joinToString().contains("${metricLabel(other)}:"))
            }
        }
    }

    @Test fun everyConditionAndAttributionHasAnAccessibleTextualMeaning() {
        assertNotEquals(weatherConditionLabel(null), weatherConditionLabel(WeatherCondition.UNKNOWN))
        assertTrue(WeatherCondition.entries.all { weatherConditionLabel(it).isNotBlank() })
        assertEquals(4, WEATHER_ATTRIBUTIONS.size)
        assertTrue(WEATHER_ATTRIBUTIONS.all { it.first.isNotBlank() && it.second.startsWith("https://") })
        assertEquals(setOf("Open-Meteo", "ERA5 / Copernicus", "CC BY 4.0", "GeoNames"), WEATHER_ATTRIBUTIONS.map { it.first }.toSet())
    }
}
