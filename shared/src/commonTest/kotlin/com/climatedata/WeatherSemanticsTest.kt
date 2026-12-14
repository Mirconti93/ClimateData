package com.climatedata

import com.climatedata.domain.model.*
import kotlin.test.*
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class WeatherSemanticsTest {
    // Independent fixture from Open-Meteo's documented WMO subset; no live API in tests.
    private val documented = mapOf(
        0 to WeatherCondition.CLEAR_SKY, 1 to WeatherCondition.MAINLY_CLEAR,
        2 to WeatherCondition.PARTLY_CLOUDY, 3 to WeatherCondition.OVERCAST,
        45 to WeatherCondition.FOG, 48 to WeatherCondition.DEPOSITING_RIME_FOG,
        51 to WeatherCondition.LIGHT_DRIZZLE, 53 to WeatherCondition.MODERATE_DRIZZLE,
        55 to WeatherCondition.DENSE_DRIZZLE, 56 to WeatherCondition.LIGHT_FREEZING_DRIZZLE,
        57 to WeatherCondition.DENSE_FREEZING_DRIZZLE, 61 to WeatherCondition.SLIGHT_RAIN,
        63 to WeatherCondition.MODERATE_RAIN, 65 to WeatherCondition.HEAVY_RAIN,
        66 to WeatherCondition.LIGHT_FREEZING_RAIN, 67 to WeatherCondition.HEAVY_FREEZING_RAIN,
        71 to WeatherCondition.SLIGHT_SNOWFALL, 73 to WeatherCondition.MODERATE_SNOWFALL,
        75 to WeatherCondition.HEAVY_SNOWFALL, 77 to WeatherCondition.SNOW_GRAINS,
        80 to WeatherCondition.SLIGHT_RAIN_SHOWERS, 81 to WeatherCondition.MODERATE_RAIN_SHOWERS,
        82 to WeatherCondition.VIOLENT_RAIN_SHOWERS, 85 to WeatherCondition.SLIGHT_SNOW_SHOWERS,
        86 to WeatherCondition.HEAVY_SNOW_SHOWERS, 95 to WeatherCondition.THUNDERSTORM,
        96 to WeatherCondition.THUNDERSTORM_WITH_SLIGHT_HAIL, 97 to WeatherCondition.HEAVY_THUNDERSTORM,
        99 to WeatherCondition.THUNDERSTORM_WITH_HEAVY_HAIL,
    )
    private val date = LocalDate(2025, 8, 1)

    @Test fun everyDocumentedWmoCodeHasItsOwnSemanticCondition() {
        assertEquals(29, documented.size)
        for ((code, expected) in documented) {
            assertEquals(expected, WeatherCondition.fromWmoCode(code), "WMO $code")
            assertEquals(code, expected.wmoCode)
        }
        assertEquals(documented.values.toSet(), WeatherCondition.entries.filter { it != WeatherCondition.UNKNOWN }.toSet())
        assertEquals(29, documented.values.toSet().size)
    }

    @Test fun allUnsupportedCodesAreUnknownRatherThanClearOrMissing() {
        for (code in (-1..100).filter { it !in documented } + listOf(Int.MIN_VALUE, Int.MAX_VALUE, 999)) {
            assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromWmoCode(code))
            val day = DailyWeather(date, null, null, null, code)
            assertEquals(code, day.weatherCode)
            assertEquals(CellStatus.AVAILABLE, day.weatherCondition.status)
            assertEquals(WeatherCondition.UNKNOWN, day.weatherCondition.value)
        }
    }

    @Test fun missingCodeAndClearSkyAreDifferent() {
        assertNull(WeatherCondition.fromWmoCode(null))
        val missing = DailyWeather(date, null, null, null, null)
        assertNull(missing.condition)
        assertEquals(CellStatus.MISSING, missing.weatherCondition.status)
        assertNull(missing.weatherCondition.value)
        val clear = missing.copy(weatherCode = 0)
        assertEquals(CellStatus.AVAILABLE, clear.weatherCondition.status)
        assertEquals(WeatherCondition.CLEAR_SKY, clear.condition)
    }

    @Test fun zeroAndNegativeTemperaturesRemainAvailableInCelsius() {
        val day = DailyWeather(date, -5.0, 0.0, 4.0, 3)
        assertEquals(date, day.date)
        assertEquals(-5.0, day.minimum.value)
        assertEquals(0.0, day.mean.value)
        assertEquals(4.0, day.maximum.value)
        assertEquals(listOf(CellStatus.AVAILABLE, CellStatus.AVAILABLE, CellStatus.AVAILABLE), listOf(day.minimum.status, day.mean.status, day.maximum.status))
    }

    @Test fun providerMeanIsNotTheMidpointOfMinimumAndMaximum() {
        val day = DailyWeather(date, 10.0, 12.3, 20.0, 0)
        assertEquals(12.3, day.meanCelsius)
        assertEquals(12.3, day.mean.value)
        assertNotEquals(15.0, day.mean.value)
    }

    @Test fun missingMeanIsNotSynthesizedFromAvailableExtremes() {
        val day = DailyWeather(date, 10.0, null, 20.0, 0)
        assertNull(day.meanCelsius)
        assertNull(day.mean.value)
        assertEquals(CellStatus.MISSING, day.mean.status)
        assertEquals(CellStatus.AVAILABLE, day.minimum.status)
        assertEquals(CellStatus.AVAILABLE, day.maximum.status)
    }

    @Test fun eachMissingMeasurementIsIndependent() {
        val days = listOf(
            DailyWeather(date, null, 12.0, 20.0, 0),
            DailyWeather(date, 10.0, null, 20.0, 0),
            DailyWeather(date, 10.0, 12.0, null, 0),
        )
        assertEquals(listOf(CellStatus.MISSING, CellStatus.AVAILABLE, CellStatus.AVAILABLE), days.map { it.minimum.status })
        assertEquals(listOf(CellStatus.AVAILABLE, CellStatus.MISSING, CellStatus.AVAILABLE), days.map { it.mean.status })
        assertEquals(listOf(CellStatus.AVAILABLE, CellStatus.AVAILABLE, CellStatus.MISSING), days.map { it.maximum.status })
    }

    @Test fun missingAndNonApplicableCellsRemainDistinct() {
        val missing = WeatherCell<Double>(CellStatus.MISSING)
        val nonexistent = WeatherCell<Double>(CellStatus.NOT_APPLICABLE)
        assertNull(missing.value)
        assertNull(nonexistent.value)
        assertNotEquals(missing.status, nonexistent.status)
        val plan = com.climatedata.domain.usecase.BuildComparisonPlan().execute(
            ComparisonQuery(Location(1, "Legnano", 45.6, 8.9, "Europe/Rome"), LocalDate(2024, 2, 29), LocalDate(2024, 2, 29), 1))
        assertNull(plan.dateAt(1, CalendarPosition(0, 2, 29)))
        assertTrue(plan.series(1).dates().none())
    }

    @Test fun coveragePublicationAndFailureNeverBecomeMissingOrZero() {
        for (status in listOf(CellStatus.OUT_OF_COVERAGE, CellStatus.PENDING_PUBLICATION)) {
            val cell = WeatherCell<Double>(status)
            assertNull(cell.value)
            assertNull(cell.error)
            assertNotEquals(CellStatus.MISSING, cell.status)
        }
        for (error in RetrievalError.entries) {
            val cell = WeatherCell<Double>(CellStatus.FAILED, error = error)
            assertEquals(error, cell.error)
            assertNull(cell.value)
            assertEquals(CellStatus.FAILED, cell.status)
        }
    }

    @Test fun cellsRejectContradictoryValuesAndErrors() {
        assertFailsWith<IllegalArgumentException> { WeatherCell<Double>(CellStatus.AVAILABLE) }
        for (status in CellStatus.entries.filter { it != CellStatus.AVAILABLE }) {
            assertFailsWith<IllegalArgumentException> { WeatherCell(status, 0.0) }
        }
        assertFailsWith<IllegalArgumentException> { WeatherCell<Double>(CellStatus.FAILED) }
        for (status in CellStatus.entries.filter { it != CellStatus.FAILED }) {
            assertFailsWith<IllegalArgumentException> { WeatherCell<Double>(status, error = RetrievalError.NETWORK) }
        }
    }

    @Test fun nonFiniteTemperaturesCannotEnterDailyWeather() {
        for (invalid in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { DailyWeather(date, invalid, 0.0, 1.0, 0) }
            assertFailsWith<IllegalArgumentException> { DailyWeather(date, 0.0, invalid, 1.0, 0) }
            assertFailsWith<IllegalArgumentException> { DailyWeather(date, 0.0, 1.0, invalid, 0) }
        }
    }

    @Test fun era5ProvenancePreservesGridAndRequestedCoordinatesSeparately() {
        val requested = GeoCoordinates(45.59788, 8.91506)
        val grid = GeoCoordinates(45.5, 9.0)
        val instant = Instant.parse("2025-09-01T12:30:00Z")
        val provenance = DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5,
            DatasetNature.REANALYSIS, requested, grid, "Europe/Rome", instant)
        assertEquals(WeatherSource.OPEN_METEO, provenance.source)
        assertEquals(WeatherDataset.ERA5, provenance.dataset)
        assertEquals(DatasetNature.REANALYSIS, provenance.nature)
        assertEquals(requested, provenance.requestedCoordinates)
        assertEquals(grid, provenance.gridCoordinates)
        assertNotEquals(requested, grid)
        assertEquals("Europe/Rome", provenance.timeZoneId)
        assertEquals(instant, provenance.retrievedAt)
    }

    @Test fun invalidCoordinatesAndMissingProvenanceTimeZoneAreRejected() {
        for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, -90.1, 90.1)) {
            assertFailsWith<IllegalArgumentException> { GeoCoordinates(value, 0.0) }
        }
        for (value in listOf(Double.NaN, Double.NEGATIVE_INFINITY, -180.1, 180.1)) {
            assertFailsWith<IllegalArgumentException> { GeoCoordinates(0.0, value) }
        }
        assertEquals(GeoCoordinates(0.0, 0.0), GeoCoordinates(0.0, 0.0))
        for (zone in listOf("", " ")) {
            assertFailsWith<IllegalArgumentException> {
                DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
                    GeoCoordinates(0.0, 0.0), GeoCoordinates(0.0, 0.0), zone, Instant.parse("2025-01-01T00:00:00Z"))
            }
        }
    }
}
