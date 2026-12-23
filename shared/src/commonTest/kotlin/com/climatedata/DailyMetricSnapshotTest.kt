package com.climatedata

import com.climatedata.domain.model.*
import com.climatedata.domain.repository.*
import com.climatedata.domain.usecase.GetWeatherComparison
import kotlin.test.*
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class DailyMetricSnapshotTest {
    private val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome")
    private val query = ComparisonQuery(location, LocalDate(2025, 8, 1), LocalDate(2025, 8, 2), 1)
    private val extra = DailyMetricDescriptor("extra", "mm", DailyMetricKind.NUMBER)
    private fun success(window: WeatherWindow, descriptor: DailyMetricDescriptor = extra, missing: Boolean = false): WeatherLoadResult.Success {
        val days = (window.startDate.toEpochDays()..window.endDate.toEpochDays()).map { epoch ->
            DailyWeather(LocalDate.fromEpochDays(epoch), null, null, null, null, DailyMetrics(listOf(
                DailyMetric(descriptor, if (missing) DailyMetricValue.Missing else DailyMetricValue.Number(4.0)))))
        }
        return WeatherLoadResult.Success(days, DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
            GeoCoordinates(45.6, 8.9), GeoCoordinates(45.5, 9.0), "Europe/Rome", Instant.parse("2026-01-01T00:00:00Z")), metricDescriptors = listOf(descriptor))
    }

    @Test fun delayedAdditionalMetricSurvivesAllDayAndYearProjections() = runTest {
        val updates = mutableListOf<ComparisonSnapshot>()
        val repository = object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
                delay(if (window.startDate.year == 2025) 100 else 200)
                return if (window.startDate.year == 2025) success(window).copy(days = success(window).days.map { it.copy(additionalMetrics = DailyMetrics()) }, metricDescriptors = emptyList())
                else success(window)
            }
        }
        val result = GetWeatherComparison(repository).execute(query) { updates += it }
        assertFalse(updates.first().metricDescriptors.any { it.id == extra.id })
        assertTrue(result.metricDescriptors.any { it == extra })
        for (day in 1..2) {
            assertEquals(DailyMetricValue.Number(4.0), result.day(1, CalendarPosition(0, 8, day)).weather?.metrics?.get(extra.id)?.value)
            assertNull(result.day(0, CalendarPosition(0, 8, day)).weather?.metrics?.get(extra.id))
        }
        assertEquals(CellStatus.AVAILABLE, result.day(1, CalendarPosition(0, 8, 1)).status)
        assertTrue(result.hasAvailableData)
        assertTrue(result.hasIncompleteData)
        assertFalse(updates.first().metricDescriptors.any { it.id == extra.id })
    }

    @Test fun conflictingUnitsOrKindsFailOnlyTheConflictingWindow() = runTest {
        for (descriptor in listOf(extra.copy(unit = "cm"), extra.copy(kind = DailyMetricKind.TEXT))) {
            val result = GetWeatherComparison(object : WeatherRepository {
                override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
                    if (window.startDate.year == 2024) delay(50)
                    val original = success(window)
                    return if (window.startDate.year == 2025) original
                    else original.copy(days = emptyList(), metricDescriptors = listOf(descriptor))
                }
            }).execute(query)
            assertEquals(1, result.failedWindows)
            assertEquals(RetrievalError.MALFORMED_RESPONSE, result.day(1, CalendarPosition(0, 8, 1)).error)
            assertEquals(DailyMetricValue.Number(4.0), result.day(0, CalendarPosition(0, 8, 1)).weather?.metrics?.get(extra.id)?.value)
            assertEquals(extra, result.metricDescriptors.first { it.id == extra.id })
        }
    }

    @Test fun missingDescriptorTypeCanBeRefinedWithoutLosingNullSeries() = runTest {
        val unknown = extra.copy(kind = DailyMetricKind.UNSPECIFIED, unit = null)
        val result = GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult =
                if (window.startDate.year == 2025) success(window, unknown, missing = true) else success(window)
        }).execute(query)
        assertEquals(0, result.failedWindows)
        assertEquals(extra, result.metricDescriptors.first { it.id == extra.id })
        assertEquals(DailyMetricValue.Missing, result.day(0, CalendarPosition(0, 8, 1)).weather?.metrics?.get(extra.id)?.value)
    }

    @Test fun retryPreservesCatalogPartialValuesAndOriginalSnapshots() = runTest {
        val calls = mutableListOf<WeatherWindow>()
        var fail = true
        val comparison = GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
                calls += window
                return if (window.startDate.year == 2024 && fail) WeatherLoadResult.Failure(RetrievalError.NETWORK) else success(window)
            }
        })
        val before = comparison.execute(query)
        fail = false
        val after = comparison.retry(before)
        assertEquals(3, calls.size)
        assertEquals(1, before.failedWindows)
        assertEquals(0, after.failedWindows)
        assertEquals(before.query, after.query)
        assertEquals(before.metricDescriptors, after.metricDescriptors)
        assertEquals(DailyMetricValue.Number(4.0), after.day(1, CalendarPosition(0, 8, 2)).weather?.metrics?.get(extra.id)?.value)
    }

    @Test fun freezesDescriptorListsAndKeepsCatalogWithNoDays() = runTest {
        val descriptors = mutableListOf(extra)
        val result = GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult =
                success(window).copy(days = emptyList(), metricDescriptors = descriptors)
        }).execute(query)
        descriptors.clear()
        assertEquals(listOf(extra), result.metricDescriptors)
        assertFalse(result.hasAvailableData)
    }
}
