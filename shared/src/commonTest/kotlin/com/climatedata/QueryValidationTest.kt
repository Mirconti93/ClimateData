package com.climatedata

import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import com.climatedata.domain.usecase.ValidateComparisonQuery
import kotlin.coroutines.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class QueryValidationTest {
    private val location = Location(3174921, "Legnano", 45.59788, 8.91506, "Europe/Rome")
    private val input = ComparisonQueryInput(location, "2025-08-01", "2025-08-30", "20")
    private val clock = object : Clock { override fun now() = Instant.parse("2025-09-01T00:00:00Z") }

    private class Spy : WeatherRepository {
        var calls = 0
        var window: WeatherWindow? = null
        var location: Location? = null
        override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
            calls++
            this.location = location
            this.window = window
            return WeatherLoadResult.Success(emptyList(), DataProvenance(
                WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
                GeoCoordinates(location.latitude, location.longitude), GeoCoordinates(location.latitude, location.longitude),
                requireNotNull(location.timeZoneId), Instant.parse("2025-09-01T00:00:00Z"),
            ))
        }
    }

    /** Exercise the submission boundary using the domain repository contract, without HTTP. */
    private fun submit(input: ComparisonQueryInput, clock: Clock = this.clock): Pair<QueryValidationResult, Spy> {
        val spy = Spy()
        val result = ValidateComparisonQuery(clock).execute(input)
        if (result is QueryValidationResult.Valid) {
            var completed = false
            val request: suspend () -> Unit = {
                spy.load(result.query.location, WeatherWindow(result.query.startDate, result.query.endDate))
            }
            request.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { result.getOrThrow(); completed = true }
            })
            assertTrue(completed, "Deterministic spy must complete synchronously")
        }
        return result to spy
    }

    private fun invalid(input: ComparisonQueryInput, field: QueryField, error: QueryValidationError) {
        val (result, spy) = submit(input)
        assertEquals(error, assertIs<QueryValidationResult.Invalid>(result).errors[field])
        assertEquals(0, spy.calls, "Invalid input must not submit a weather request")
    }

    @Test fun validQueryPreservesLocationAndFullDates() {
        val (result, spy) = submit(input)
        val query = assertIs<QueryValidationResult.Valid>(result).query
        assertEquals(location, query.location)
        assertEquals(LocalDate(2025, 8, 1), query.startDate)
        assertEquals(LocalDate(2025, 8, 30), query.endDate)
        assertEquals(20, query.precedingYears)
        assertEquals(1, spy.calls)
        assertEquals(location, spy.location)
        assertEquals(WeatherWindow(query.startDate, query.endDate), spy.window)
    }

    @Test fun noSelectedLocationPreventsWeatherRequests() =
        invalid(input.copy(location = null), QueryField.LOCATION, QueryValidationError.REQUIRED_LOCATION)

    @Test fun missingDatesPreventWeatherRequests() {
        for (raw in listOf(null, "", "  ")) {
            invalid(input.copy(startDate = raw), QueryField.START_DATE, QueryValidationError.REQUIRED_DATE)
            invalid(input.copy(endDate = raw), QueryField.END_DATE, QueryValidationError.REQUIRED_DATE)
        }
    }

    @Test fun malformedAndImpossibleDatesPreventWeatherRequests() {
        for (raw in listOf("2025-02-30", "2025-02-29", "2025-13-01", "2025-00-01", "2025-01-00", "2025-04-31", "01/08/2025", "2025-8-01", "NaN")) {
            invalid(input.copy(startDate = raw), QueryField.START_DATE, QueryValidationError.INVALID_DATE)
            invalid(input.copy(endDate = raw), QueryField.END_DATE, QueryValidationError.INVALID_DATE)
        }
    }

    @Test fun calendarYearsOutsideOneTo9999AreRejected() {
        for (raw in listOf("0000-01-01", "10000-01-01", "-0001-01-01", "+2025-01-01")) {
            invalid(input.copy(startDate = raw), QueryField.START_DATE, QueryValidationError.INVALID_DATE)
            invalid(input.copy(endDate = raw), QueryField.END_DATE, QueryValidationError.INVALID_DATE)
        }
    }

    @Test fun reversedIntervalPreventsWeatherRequests() =
        invalid(input.copy(endDate = "2025-07-31"), QueryField.END_DATE, QueryValidationError.INVERTED_INTERVAL)

    @Test fun singleDayAndLeapDayAreValid() {
        for (date in listOf("2025-08-01", "2024-02-29")) {
            val (result, spy) = submit(input.copy(startDate = date, endDate = date))
            assertIs<QueryValidationResult.Valid>(result)
            assertEquals(1, spy.calls)
        }
    }

    @Test fun absentNonPositiveFractionalAndHugeHistoryPreventWeatherRequests() {
        for (raw in listOf(null, "", " ", "0", "-1", "1.5", "1.0", "1e2", "NaN", "Infinity", "2147483648", "9".repeat(100_000))) {
            invalid(input.copy(precedingYears = raw), QueryField.PRECEDING_YEARS, QueryValidationError.INVALID_HISTORY_LENGTH)
        }
    }

    @Test fun historicalYearMustRemainRepresentable() {
        for (n in listOf("2025", "9999")) {
            invalid(input.copy(precedingYears = n), QueryField.PRECEDING_YEARS, QueryValidationError.INVALID_HISTORY_LENGTH)
        }
        val (result, spy) = submit(input.copy(precedingYears = "2024"))
        assertEquals(2024, assertIs<QueryValidationResult.Valid>(result).query.precedingYears)
        assertEquals(1, spy.calls)
        invalid(input.copy(startDate = "0001-01-01", precedingYears = "1"), QueryField.PRECEDING_YEARS, QueryValidationError.INVALID_HISTORY_LENGTH)
    }

    @Test fun maximumCalendarYearIsAcceptedWithAnAppropriateClock() {
        val farClock = object : Clock { override fun now() = Instant.parse("9999-12-31T12:00:00Z") }
        assertIs<QueryValidationResult.Valid>(submit(input.copy(startDate = "9999-01-01", endDate = "9999-12-31", precedingYears = "9998"), farClock).first)
    }

    @Test fun missingTimeZoneNeverFallsBackToDevice() {
        for (zone in listOf(null, "", "  ")) {
            invalid(input.copy(location = location.copy(timeZoneId = zone)), QueryField.LOCATION, QueryValidationError.MISSING_TIME_ZONE)
        }
    }

    @Test fun unsupportedTimeZonePreventsWeatherRequests() =
        invalid(input.copy(location = location.copy(timeZoneId = "Not/AZone")), QueryField.LOCATION, QueryValidationError.UNSUPPORTED_TIME_ZONE)

    @Test fun futurePeriodPreventsWeatherRequests() =
        invalid(input.copy(endDate = "2025-09-02"), QueryField.END_DATE, QueryValidationError.FUTURE_PERIOD)

    @Test fun todayIsComputedInSelectedLocationNotDeviceTimeZone() {
        // One fixed instant is Aug 31 in Los Angeles but Sep 1 in Tokyo.
        val fixed = object : Clock { override fun now() = Instant.parse("2025-09-01T00:30:00Z") }
        val day = input.copy(startDate = "2025-09-01", endDate = "2025-09-01")
        val (west, westSpy) = submit(day.copy(location = location.copy(timeZoneId = "America/Los_Angeles")), fixed)
        assertEquals(QueryValidationError.FUTURE_PERIOD, assertIs<QueryValidationResult.Invalid>(west).errors[QueryField.END_DATE])
        assertEquals(0, westSpy.calls)
        assertIs<QueryValidationResult.Valid>(submit(day.copy(location = location.copy(timeZoneId = "Asia/Tokyo")), fixed).first)
    }

    @Test fun errorsForMultipleFieldsAreRetained() {
        val (result, spy) = submit(ComparisonQueryInput(null, "invalid", null, "0"))
        assertEquals(QueryField.entries.toSet(), assertIs<QueryValidationResult.Invalid>(result).errors.keys)
        assertEquals(0, spy.calls)
    }

    @Test fun numericLeadingZerosAndOuterWhitespacePreserveTheValue() {
        val (result, spy) = submit(input.copy(precedingYears = "  " + "0".repeat(100) + "20  "))
        assertEquals(20, assertIs<QueryValidationResult.Valid>(result).query.precedingYears)
        assertEquals(1, spy.calls)
    }

    @Test fun correctedSubmissionIsValidAndReferenceDoesNotShiftWithClock() {
        val validator = ValidateComparisonQuery(clock)
        assertIs<QueryValidationResult.Invalid>(validator.execute(input.copy(precedingYears = "0")))
        val query = assertIs<QueryValidationResult.Valid>(validator.execute(input)).query
        val laterClock = object : Clock { override fun now() = Instant.parse("2027-01-01T00:00:00Z") }
        assertEquals(query, assertIs<QueryValidationResult.Valid>(ValidateComparisonQuery(laterClock).execute(input)).query)
    }
}
