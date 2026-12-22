package com.climatedata

import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import com.climatedata.domain.usecase.GetWeatherComparison
import kotlin.test.*
import kotlin.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ComparisonExecutionTest {
    private val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome")
    private fun query(start: String = "2025-08-01", end: String = "2025-08-02", n: Int = 2) =
        ComparisonQuery(location, LocalDate.parse(start), LocalDate.parse(end), n)
    private fun success(location: Location, window: WeatherWindow): WeatherLoadResult.Success {
        val days = (window.startDate.toEpochDays()..window.endDate.toEpochDays()).map {
            val date = LocalDate.fromEpochDays(it)
            DailyWeather(date, 1.0, 2.0, 3.0, 0)
        }
        return WeatherLoadResult.Success(days, DataProvenance(WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
            GeoCoordinates(location.latitude, location.longitude), GeoCoordinates(45.5, 9.0), requireNotNull(location.timeZoneId), Instant.parse("2026-01-01T00:00:00Z")))
    }
    private inner class FakeRepository(var answer: suspend (Location, WeatherWindow) -> WeatherLoadResult = { location, window -> success(location, window) }) : WeatherRepository {
        val calls = mutableListOf<WeatherRequest>()
        var active = 0
        var maximum = 0
        override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
            calls += WeatherRequest(location, window)
            active++; maximum = maxOf(maximum, active)
            return try { answer(location, window) } finally { active-- }
        }
    }

    @Test fun initialProgressAndFinalSnapshotsAreIndependentValues() = runTest {
        val repository = FakeRepository { location, window -> delay(100); success(location, window) }
        val updates = mutableListOf<ComparisonSnapshot>()
        val submitted = query()
        val result = GetWeatherComparison(repository).execute(submitted) { updates += it }
        assertEquals(submitted, result.query)
        assertTrue(updates.first().isLoading)
        assertEquals(0, updates.first().completedWindows)
        assertTrue(updates.first().windows.all { it.result == null && !it.loading })
        assertNull(updates.first().day(2, CalendarPosition(0, 8, 1)).status)
        assertFalse(updates.first().day(2, CalendarPosition(0, 8, 1)).isLoading)
        assertTrue(updates.any { it.day(2, CalendarPosition(0, 8, 1)).isLoading })
        assertEquals(result.totalWindows, result.completedWindows)
        assertFalse(result.isLoading)
        assertFalse(result.hasIncompleteData)
        assertTrue(updates.any { it.windows.any { window -> window.loading } })
        assertEquals(updates.map { it.completedWindows }.sorted(), updates.map { it.completedWindows })
        assertEquals(2, repository.maximum)
        assertEquals(0, repository.active)
    }

    @Test fun twentyHistoricalYearsKeepAllTwentyOneSeriesEvenWhenOneFails() = runTest {
        val repository = FakeRepository { location, window ->
            if (window.startDate.year == 2010) WeatherLoadResult.Failure(RetrievalError.NETWORK) else success(location, window)
        }
        val result = GetWeatherComparison(repository).execute(query(end = "2025-08-30", n = 20))
        assertEquals(21, result.plan.seriesCount)
        assertEquals(21, repository.calls.size)
        assertEquals((2025 downTo 2005).toList(), result.plan.seriesPage(limit = 21).map { it.startYear })
        assertEquals(30, result.plan.positions().count())
        assertEquals(CellStatus.FAILED, result.day(15, CalendarPosition(0, 8, 1)).status)
        assertEquals(RetrievalError.NETWORK, result.day(15, CalendarPosition(0, 8, 1)).error)
        assertEquals(1.0, result.day(0, CalendarPosition(0, 8, 1)).weather?.minimumCelsius)
        assertTrue(result.isPartial)
        assertEquals(1, result.failedWindows)
    }

    @Test fun validSeriesRemainReadableWhileOtherWindowsArePendingOrFailed() = runTest {
        val repository = FakeRepository { location, window ->
            if (window.startDate.year == 2025) { delay(1000); WeatherLoadResult.Failure(RetrievalError.SERVICE) }
            else { delay(100); success(location, window) }
        }
        val updates = mutableListOf<ComparisonSnapshot>()
        val result = GetWeatherComparison(repository).execute(query()) { updates += it }
        val partial = updates.first { it.hasAvailableData && it.isLoading }
        assertTrue(partial.isPartial)
        assertEquals(CellStatus.AVAILABLE, partial.day(2, CalendarPosition(0, 8, 1)).status)
        assertEquals(CellStatus.AVAILABLE, result.day(2, CalendarPosition(0, 8, 1)).status)
        assertEquals(CellStatus.FAILED, result.day(0, CalendarPosition(0, 8, 1)).status)
    }

    @Test fun retryKeepsOriginalQueryAndDoesNotReloadSuccessfulWindows() = runTest {
        val submitted = query()
        var draft = submitted
        val repository = FakeRepository { location, window ->
            if (window.startDate.year == 2024) WeatherLoadResult.Failure(RetrievalError.NETWORK) else success(location, window)
        }
        val useCase = GetWeatherComparison(repository)
        val failed = useCase.execute(submitted)
        val successes = failed.windows.filter { it.result is WeatherLoadResult.Success }
        draft = draft.copy(location = location.copy(id = 9, name = "Tokyo", latitude = 35.0, longitude = 139.0, timeZoneId = "Asia/Tokyo"), startDate = LocalDate(2022, 1, 1), endDate = LocalDate(2022, 1, 2), precedingYears = 1)
        val before = repository.calls.size
        repository.answer = { location, window -> success(location, window) }
        val recovered = useCase.retry(failed)
        assertNotEquals(draft, recovered.query)
        assertEquals(submitted, recovered.query)
        assertEquals(before + 1, repository.calls.size)
        assertEquals(location, repository.calls.last().location)
        assertEquals(2024, repository.calls.last().window.startDate.year)
        assertTrue(successes.all { old -> recovered.windows.any { it.request == old.request && it.result === old.result } })
        assertFalse(recovered.hasIncompleteData)
        assertEquals(1, failed.failedWindows)
    }

    @Test fun cancelledExecutionCanResumeOnlyFailedAndNotYetLoadedWindows() = runTest {
        var last: ComparisonSnapshot? = null
        val repository = FakeRepository { location, window ->
            if (window.startDate.year == 2021) { delay(10); success(location, window) } else { delay(10_000); success(location, window) }
        }
        val useCase = GetWeatherComparison(repository)
        val running = launch { useCase.execute(query(n = 4)) { last = it } }
        advanceTimeBy(11); runCurrent()
        val retained = requireNotNull(last)
        assertEquals(1, retained.completedWindows)
        running.cancelAndJoin()
        assertEquals(0, repository.active)
        repository.answer = { location, window -> success(location, window) }
        val before = repository.calls.size
        val resumed = useCase.retry(retained)
        assertEquals(retained.totalWindows - 1, repository.calls.size - before)
        assertEquals(resumed.totalWindows, resumed.completedWindows)
        assertFalse(resumed.isLoading)
        assertEquals(CellStatus.AVAILABLE, resumed.day(2, CalendarPosition(0, 8, 1)).status)
    }

    @Test fun rateLimitAndTimeoutAreTypedWithoutAutomaticRetry() = runTest {
        val repository = FakeRepository { _, window ->
            delay(100)
            WeatherLoadResult.Failure(if (window.startDate.year == 2024) RetrievalError.RATE_LIMITED else RetrievalError.TIMEOUT)
        }
        val result = GetWeatherComparison(repository).execute(query(n = 1))
        assertEquals(2, repository.calls.size)
        assertEquals(2, result.failedWindows)
        assertEquals(RetrievalError.RATE_LIMITED, result.day(1, CalendarPosition(0, 8, 1)).error)
        assertEquals(RetrievalError.TIMEOUT, result.day(0, CalendarPosition(0, 8, 1)).error)
        assertFalse(result.isLoading)
    }

    @Test fun cancellationExceptionsAndCallerTimeoutAreNeverConvertedToWindowErrors() = runTest {
        val cancelled = FakeRepository { _, _ -> throw CancellationException("cancel comparison") }
        assertFailsWith<CancellationException> { GetWeatherComparison(cancelled).execute(query()) }
        assertEquals(0, cancelled.active)
        val slow = FakeRepository { _, _ -> awaitCancellation() }
        assertFailsWith<TimeoutCancellationException> { withTimeout(500) { GetWeatherComparison(slow).execute(query()) } }
        assertEquals(0, slow.active)
    }

    @Test fun nonApplicableLeapDayDoesNotCreateFakeRequestsOrData() = runTest {
        val repository = FakeRepository()
        val result = GetWeatherComparison(repository).execute(query("2024-02-29", "2024-02-29", 4))
        assertEquals(5, result.plan.seriesCount)
        assertEquals(2, repository.calls.size)
        for (offset in 1..3) {
            assertEquals(CellStatus.NOT_APPLICABLE, result.day(offset, CalendarPosition(0, 2, 29)).status)
            assertNull(result.day(offset, CalendarPosition(0, 2, 29)).weather)
        }
    }

    @Test fun crossYearOverlapsAreDeduplicatedAndDistributedToEachSeries() = runTest {
        val repository = FakeRepository()
        val result = GetWeatherComparison(repository).execute(query("2024-01-01", "2025-01-02", 1))
        assertEquals(3, repository.calls.size)
        assertTrue(repository.calls.all { it.window.endDate.toEpochDays() - it.window.startDate.toEpochDays() + 1 <= 366 })
        assertEquals(LocalDate(2025, 1, 2), result.day(0, CalendarPosition(1, 1, 2)).weather?.date)
        assertEquals(LocalDate(2024, 1, 2), result.day(1, CalendarPosition(1, 1, 2)).weather?.date)
        val requested = repository.calls.flatMap { (it.window.startDate.toEpochDays()..it.window.endDate.toEpochDays()).toList() }
        assertEquals(requested.size, requested.toSet().size)
    }

    @Test fun unavailableRangesKeepReasonsAndAreNotRetriedAsNetworkFailures() = runTest {
        val repository = FakeRepository { _, window -> WeatherLoadResult.Unavailable(listOf(UnavailableWeatherWindow(window, CellStatus.OUT_OF_COVERAGE))) }
        val useCase = GetWeatherComparison(repository)
        val result = useCase.execute(query("1939-08-01", "1939-08-02", 2))
        assertEquals(3, result.plan.seriesCount)
        assertEquals(CellStatus.OUT_OF_COVERAGE, result.day(0, CalendarPosition(0, 8, 1)).status)
        assertNull(result.day(0, CalendarPosition(0, 8, 1)).provenance)
        val before = repository.calls.size
        assertFalse(useCase.retry(result).isLoading)
        assertEquals(before, repository.calls.size)
    }

    @Test fun partialSuccessRetainsPublicationReasonsAndDoesNotInventMissingDays() = runTest {
        val repository = FakeRepository { location, window ->
            success(location, window).copy(days = emptyList(), unavailable = listOf(UnavailableWeatherWindow(WeatherWindow(window.startDate, window.startDate), CellStatus.PENDING_PUBLICATION)))
        }
        val result = GetWeatherComparison(repository).execute(query())
        assertEquals(CellStatus.PENDING_PUBLICATION, result.day(0, CalendarPosition(0, 8, 1)).status)
        assertEquals(CellStatus.MISSING, result.day(0, CalendarPosition(0, 8, 2)).status)
        assertTrue(result.hasIncompleteData)
        assertFalse(result.hasAvailableData)
        assertNotNull(result.day(0, CalendarPosition(0, 8, 1)).provenance)
    }

    @Test fun repositoryOwnedListsCannotMutatePublishedSnapshots() = runTest {
        val supplied = mutableListOf<DailyWeather>()
        val unavailable = mutableListOf<UnavailableWeatherWindow>()
        val repository = FakeRepository { location, window ->
            success(location, window).also { supplied.clear(); supplied.addAll(it.days) }.copy(days = supplied, unavailable = unavailable)
        }
        val result = GetWeatherComparison(repository).execute(query(n = 1))
        supplied.clear()
        unavailable += UnavailableWeatherWindow(WeatherWindow(LocalDate(2025, 8, 1), LocalDate(2025, 8, 1)), CellStatus.PENDING_PUBLICATION)
        assertEquals(2, (result.windows.first().result as WeatherLoadResult.Success).days.size)
        assertEquals(CellStatus.AVAILABLE, result.day(0, CalendarPosition(0, 8, 1)).status)
    }

    @Test fun concurrentSessionsOnOneUseCaseDoNotMixQueriesOrCancelEachOther() = runTest {
        val repository = FakeRepository { location, window -> delay(50); success(location, window) }
        val useCase = GetWeatherComparison(repository)
        val first = async { useCase.execute(query(n = 1)) }
        val secondQuery = query("2022-01-01", "2022-01-02", 2)
        val second = async { useCase.execute(secondQuery) }
        runCurrent(); first.cancelAndJoin()
        val result = second.await()
        assertEquals(secondQuery, result.query)
        assertEquals(3, result.plan.seriesCount)
        assertFalse(result.isLoading)
    }

    @Test fun initialPlanDoesNotMaterializeTheCartesianProduct() = runTest {
        var initial: ComparisonSnapshot? = null
        val repository = FakeRepository()
        assertFailsWith<CancellationException> {
            GetWeatherComparison(repository).execute(query("9998-01-01", "9999-12-31", 9997)) {
                initial = it
                throw CancellationException("stop after initial planning")
            }
        }
        assertEquals(9998, requireNotNull(initial).plan.seriesCount)
        assertTrue(requireNotNull(initial).totalWindows < 11_000)
        assertTrue(repository.calls.isEmpty())
    }

    @Test fun updatesAreSerializedAndCallbackFailureCancelsWorkers() = runTest {
        val repository = FakeRepository { location, window -> delay(10); success(location, window) }
        var callbacks = 0
        var maximumCallbacks = 0
        GetWeatherComparison(repository).execute(query()) {
            callbacks++; maximumCallbacks = maxOf(maximumCallbacks, callbacks)
            delay(1); callbacks--
        }
        assertEquals(1, maximumCallbacks)
        assertFailsWith<IllegalStateException> {
            GetWeatherComparison(repository).execute(query()) { if (it.completedWindows > 0) error("consumer failed") }
        }
        assertEquals(0, repository.active)
    }
}
