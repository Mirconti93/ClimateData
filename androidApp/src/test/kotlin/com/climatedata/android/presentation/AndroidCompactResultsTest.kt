package com.climatedata.android.presentation

import com.climatedata.domain.model.*
import com.climatedata.domain.repository.*
import com.climatedata.domain.usecase.GetWeatherComparison
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.*
import kotlin.time.Instant
import java.util.Locale

class AndroidCompactResultsTest {
    private suspend fun snapshot(start: String = "2025-08-01", end: String = start): ComparisonSnapshot {
        val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome")
        return GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult = WeatherLoadResult.Success(
                (window.startDate.toEpochDays()..window.endDate.toEpochDays()).map { DailyWeather(LocalDate.fromEpochDays(it), 0.0, 2.5, 8.0, 3) },
                DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
                    GeoCoordinates(45.6, 8.9), GeoCoordinates(45.5, 9.0), "Europe/Rome", Instant.parse("2026-01-01T00:00:00Z")))
        }).execute(assertIs<QueryValidationResult.Valid>(com.climatedata.domain.usecase.ValidateComparisonQuery(
            object : kotlin.time.Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
        ).execute(ComparisonQueryInput(location, start, end, "1"))).query)
    }

    @Test fun pageBoundariesCoverEveryElementOnce() {
        assertEquals(20, SERIES_PAGE_SIZE)
        assertEquals("Nessuna serie", seriesPageLabel(0, 0))
        for (total in listOf(1, 19, 20, 21, 39, 40, 41)) {
            val visited = mutableListOf<Int>()
            for (offset in 0 until total step SERIES_PAGE_SIZE) {
                val end = minOf(total, offset + 20)
                assertEquals("Serie ${offset + 1}-$end di $total", seriesPageLabel(offset, total))
                visited += offset until end
            }
            assertEquals((0 until total).toList(), visited)
            assertEquals(visited.size, visited.toSet().size)
        }
    }
    @Test fun invalidPageOffsetsAreRejected() {
        for ((offset, total) in listOf(-1 to 21, 0 to -1, 21 to 21, 1 to 0)) {
            assertFailsWith<IllegalArgumentException> { seriesPageLabel(offset, total) }
        }
    }
    @Test fun compactRowsShowOnlyDateAndBareValue() = runTest {
        val snapshot = snapshot()
        val row = compactResultRow(snapshot, snapshot.plan.series(1), CalendarPosition(0, 8, 1), KnownDailyMetrics.weather, Locale.US)
        assertEquals("Aug 1, 2024", row.date)
        assertEquals("coperto", row.value)
        assertFalse(row.reference)
        assertFalse(row.date.contains("Storico")); assertFalse(row.value.contains("Meteo:"))
        assertTrue(row.accessible.contains("Meteo")); assertTrue(row.accessible.contains("2024"))
    }
    @Test fun referenceIndicatorAndLocalizedNumberRemainSeparate() = runTest {
        val snapshot = snapshot()
        val row = compactResultRow(snapshot, snapshot.plan.series(0), CalendarPosition(0, 8, 1), KnownDailyMetrics.mean, Locale.ITALY)
        assertTrue(row.reference)
        assertFalse(row.date.contains("Riferimento"))
        assertEquals("2,5 °C", row.value)
        assertTrue(row.accessible.contains("Riferimento"))
        assertTrue(row.accessible.contains("Temperatura media"))
    }
    @Test fun crossYearUsesActualDayNotSeriesStartingYear() = runTest {
        val snapshot = snapshot("2024-12-31", "2025-01-02")
        val row = compactResultRow(snapshot, snapshot.plan.series(1), CalendarPosition(1, 1, 2), KnownDailyMetrics.mean, Locale.US)
        assertEquals("Jan 2, 2024", row.date)
    }
    @Test fun missingLeapDayRemainsExplicitlyNominal() = runTest {
        val snapshot = snapshot("2024-02-29")
        val row = compactResultRow(snapshot, snapshot.plan.series(1), CalendarPosition(0, 2, 29), KnownDailyMetrics.mean, Locale.US)
        assertTrue(row.date.contains("2023")); assertTrue(row.date.contains("nominale"))
        assertTrue(row.value.contains("Giorno non applicabile"))
        assertFalse(row.value.contains("Temperatura media:"))
    }
}
