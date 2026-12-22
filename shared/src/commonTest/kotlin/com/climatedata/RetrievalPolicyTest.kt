package com.climatedata

import com.climatedata.data.remote.RequestScheduler
import com.climatedata.data.repository.OpenMeteoLocationRepository
import com.climatedata.data.repository.OpenMeteoWeatherRepository
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherWindow
import com.climatedata.domain.usecase.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class RetrievalPolicyTest {
    private val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome")
    private val base = Instant.parse("2025-08-10T00:00:00Z")
    private fun window(start: String, end: String = start) = WeatherWindow(LocalDate.parse(start), LocalDate.parse(end))
    private fun body(window: WeatherWindow, missing: Boolean = false): String {
        val dates = (window.startDate.toEpochDays()..window.endDate.toEpochDays()).map { "\"${LocalDate.fromEpochDays(it)}\"" }
        val values = dates.map { if (missing) "null" else "1" }
        return """{"latitude":45.5,"longitude":9,"timezone":"Europe/Rome","daily_units":{"time":"iso8601","temperature_2m_min":"°C"},"daily":{"time":[${dates.joinToString()}],"temperature_2m_min":[${values.joinToString()}]}}"""
    }
    private suspend fun TestScope.withAdapters(engine: MockEngine, block: suspend (OpenMeteoLocationRepository, OpenMeteoWeatherRepository) -> Unit) {
        val clock = object : Clock { override fun now() = base + testScheduler.currentTime.milliseconds }
        val scheduler = RequestScheduler(nowMillis = { testScheduler.currentTime }, wait = { delay(it) }, clock = clock)
        val confined = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(testScheduler)
            engine.config.requestHandlers.forEach { addHandler(it) }
        })
        val client = HttpClient(confined)
        try { block(OpenMeteoLocationRepository(client, scheduler), OpenMeteoWeatherRepository(client, clock, scheduler)) }
        finally { client.close(); confined.close(); engine.close() }
    }

    @Test fun overlappingAndDuplicateRangesAreUnitedBeforeChunking() = runTest {
        val inputs = sequenceOf(WeatherRequest(location, window("2024-01-01", "2024-12-31")), WeatherRequest(location.copy(name = "alias"), window("2024-03-01", "2025-01-01")), WeatherRequest(location, window("2024-01-01", "2024-12-31")))
        val planned = BuildRetrievalWindows().execute(inputs).toList()
        assertEquals(listOf(window("2024-01-01", "2024-12-31"), window("2025-01-01")), planned.map { it.window })
        assertTrue(planned.all { it.window.endDate.toEpochDays() - it.window.startDate.toEpochDays() + 1 <= 366 })
    }

    @Test fun keysDoNotMergeDifferentCoordinatesOrTimeZones() = runTest {
        val range = window("2025-01-01")
        val locations = listOf(location, location.copy(latitude = 12.0), location.copy(longitude = 2.0), location.copy(timeZoneId = "Asia/Tokyo"))
        assertEquals(4, BuildRetrievalWindows().execute(locations.asSequence().map { WeatherRequest(it, range) }).count())
    }

    @Test fun largeIntervalsAreChunkedLazilyWithoutEnumeratingDays() = runTest {
        val ranges = BuildRetrievalWindows().execute(sequenceOf(WeatherRequest(location, window("0001-01-01", "9999-12-31"))))
        val first = ranges.take(2).toList()
        assertEquals(2, first.size)
        assertEquals(366L, first[0].window.endDate.toEpochDays() - first[0].window.startDate.toEpochDays() + 1)
        assertEquals(first[0].window.endDate.toEpochDays() + 1, first[1].window.startDate.toEpochDays())
    }

    @Test fun schedulerLimitsTwoInFlightAndSpacesEveryStart() = runTest {
        val scheduler = RequestScheduler(nowMillis = { testScheduler.currentTime }, wait = { delay(it) })
        val starts = mutableListOf<Long>()
        var active = 0
        var maximum = 0
        List(5) { launch { scheduler.execute { starts += testScheduler.currentTime; active++; maximum = maxOf(maximum, active); delay(5000); active-- } } }.joinAll()
        assertEquals(2, maximum)
        assertEquals(5, starts.size)
        assertTrue(starts.zipWithNext().all { (a, b) -> b - a >= 1000 })
        assertEquals(0, active)
    }

    @Test fun geocodingAndArchiveActuallyUseTheSameQueue() = runTest {
        val starts = mutableListOf<Long>()
        var active = 0
        var maximum = 0
        withAdapters(MockEngine { request ->
            starts += testScheduler.currentTime
            active++; maximum = maxOf(maximum, active)
            delay(3000); active--
            respond(if (request.url.host.startsWith("geocoding")) "{}" else body(window("2025-01-01")), HttpStatusCode.OK)
        }) { geo, archive ->
            listOf(launch { geo.search("Legnano") }, launch { archive.load(location, window("2025-01-01")) }, launch { geo.search("Roma") }, launch { archive.load(location, window("2025-01-01")) }).joinAll()
        }
        assertEquals(4, starts.size)
        assertEquals(2, maximum)
        assertTrue(starts.zipWithNext().all { (a, b) -> b - a >= 1000 })
    }

    @Test fun retryAfterExtendsAlreadyWaitingArchiveWithoutAutomaticRetry() = runTest {
        val starts = mutableListOf<Long>()
        withAdapters(MockEngine { request ->
            starts += testScheduler.currentTime
            if (request.url.host.startsWith("geocoding")) { delay(500); respond("limited", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "5")) }
            else respond(body(window("2025-01-01")), HttpStatusCode.OK)
        }) { geo, archive ->
            val limited = async { geo.search("Legnano") }
            val queued = async { archive.load(location, window("2025-01-01")) }
            assertEquals(LocationSearchResult.Failure(LocationSearchError.RATE_LIMITED), limited.await())
            assertIs<WeatherLoadResult.Success>(queued.await())
        }
        assertEquals(listOf(0L, 5500L), starts)
    }

    @Test fun httpDateRetryAfterAndMalformedHeadersAreHandled() = runTest {
        val clock = object : Clock { override fun now() = base }
        val scheduler = RequestScheduler(nowMillis = { testScheduler.currentTime }, wait = { delay(it) }, clock = clock)
        scheduler.rateLimited("Sun, 10 Aug 2025 00:00:10 GMT")
        scheduler.execute { assertEquals(10_000L, testScheduler.currentTime) }
        scheduler.rateLimited("not a date")
        scheduler.execute { assertEquals(11_000L, testScheduler.currentTime) }
    }

    @Test fun thirtySecondTimeoutMapsToTypedFailuresAndReleasesSlots() = runTest {
        withAdapters(MockEngine { delay(60_000); respond("{}", HttpStatusCode.OK) }) { geo, archive ->
            assertEquals(LocationSearchResult.Failure(LocationSearchError.TIMEOUT), geo.search("Legnano"))
            assertEquals(WeatherLoadResult.Failure(RetrievalError.TIMEOUT), archive.load(location, window("2025-01-01")))
        }
        assertEquals(60_000L, testScheduler.currentTime)
    }

    @Test fun callerCancellationIsNotTimeoutAndDoesNotLeakSchedulerSlots() = runTest {
        val scheduler = RequestScheduler(nowMillis = { testScheduler.currentTime }, wait = { delay(it) })
        val cancelled = launch { scheduler.execute { awaitCancellation() } }
        runCurrent(); cancelled.cancelAndJoin()
        assertEquals("ok", scheduler.execute { "ok" })
        assertEquals(1000L, testScheduler.currentTime)
    }

    @Test fun pre1940RetainsEverySeriesAndMakesZeroHttpCalls() = runTest {
        var calls = 0
        val plan = BuildComparisonPlan().execute(ComparisonQuery(location, LocalDate(1939, 8, 1), LocalDate(1939, 8, 2), 2))
        withAdapters(MockEngine { calls++; error("Outside coverage reached HTTP") }) { _, archive ->
            for (offset in 0 until plan.seriesCount) {
                val dates = plan.series(offset).dates().toList()
                val result = assertIs<WeatherLoadResult.Unavailable>(archive.load(location, WeatherWindow(dates.first(), dates.last())))
                assertEquals(CellStatus.OUT_OF_COVERAGE, result.windows.single().status)
            }
        }
        assertEquals(3, plan.seriesCount)
        assertEquals(listOf(1939, 1938, 1937), plan.seriesPage(limit = 3).map { it.startYear })
        assertEquals(0, calls)
    }

    @Test fun crossingCoverageClipsHttpButExplicitlyPreservesUnavailableDates() = runTest {
        var calls = 0
        withAdapters(MockEngine { request ->
            calls++
            assertEquals("1940-01-01", request.url.parameters["start_date"])
            respond(body(window("1940-01-01", "1940-01-02")), HttpStatusCode.OK)
        }) { _, archive ->
            val result = assertIs<WeatherLoadResult.Success>(archive.load(location, window("1939-12-31", "1940-01-02")))
            assertEquals(UnavailableWeatherWindow(window("1939-12-31"), CellStatus.OUT_OF_COVERAGE), result.unavailable.single())
            assertEquals(2, result.days.size)
        }
        assertEquals(1, calls)
    }

    @Test fun explicitRecentProviderRangeRecoversOnlyAcceptedPrefixOnce() = runTest {
        val ends = mutableListOf<String?>()
        withAdapters(MockEngine { request ->
            ends += request.url.parameters["end_date"]
            if (ends.size == 1) respond("""{"error":true,"reason":"Parameter 'end_date' is out of allowed range from 1940-01-01 to 2025-08-05"}""", HttpStatusCode.BadRequest)
            else respond(body(window("2025-08-04", "2025-08-05")), HttpStatusCode.OK)
        }) { _, archive ->
            val result = assertIs<WeatherLoadResult.Success>(archive.load(location, window("2025-08-04", "2025-08-08")))
            assertEquals(2, result.days.size)
            assertEquals(listOf(UnavailableWeatherWindow(window("2025-08-06", "2025-08-08"), CellStatus.PENDING_PUBLICATION)), result.unavailable)
        }
        assertEquals<List<String?>>(listOf("2025-08-08", "2025-08-05"), ends)
    }

    @Test fun uninterpretable400DoesNotCutDatesOrFallBackToForecast() = runTest {
        var calls = 0
        withAdapters(MockEngine { request ->
            calls++; assertEquals("archive-api.open-meteo.com", request.url.host)
            assertEquals("era5", request.url.parameters["models"])
            respond("""{"error":true,"reason":"bad coordinates 1940-01-01 2025-08-05"}""", HttpStatusCode.BadRequest)
        }) { _, archive -> assertEquals(WeatherLoadResult.Failure(RetrievalError.INVALID_PROVIDER_REQUEST), archive.load(location, window("2025-08-04", "2025-08-08"))) }
        assertEquals(1, calls)
    }

    @Test fun archive429AlsoPausesGeocodingAndKeepsTheFailedWindowExplicit() = runTest {
        val starts = mutableListOf<Long>()
        withAdapters(MockEngine { request ->
            starts += testScheduler.currentTime
            if (request.url.host.startsWith("archive")) respond("limited", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "4"))
            else respond("{}", HttpStatusCode.OK)
        }) { geo, archive ->
            assertEquals(WeatherLoadResult.Failure(RetrievalError.RATE_LIMITED), archive.load(location, window("2025-01-01")))
            assertIs<LocationSearchResult.Success>(geo.search("Legnano"))
        }
        assertEquals(listOf(0L, 4000L), starts)
    }

    @Test fun entirelyUnpublishedRangeDoesNotInventProvenanceOrRetry() = runTest {
        var calls = 0
        withAdapters(MockEngine {
            calls++
            respond("""{"error":true,"reason":"Parameter 'start_date' is out of allowed range from 1940-01-01 to 2025-08-05"}""", HttpStatusCode.BadRequest)
        }) { _, archive ->
            val result = assertIs<WeatherLoadResult.Unavailable>(archive.load(location, window("2025-08-07", "2025-08-09")))
            assertEquals(listOf(UnavailableWeatherWindow(window("2025-08-07", "2025-08-09"), CellStatus.PENDING_PUBLICATION)), result.windows)
        }
        assertEquals(1, calls)
    }

    @Test fun recoveryIsBoundedToOneRequestAndUntrustedRangesDoNotTrim() = runTest {
        var calls = 0
        withAdapters(MockEngine {
            calls++
            respond("""{"error":true,"reason":"Parameter 'end_date' is out of allowed range from 1940-01-01 to 2025-08-05"}""", HttpStatusCode.BadRequest)
        }) { _, archive ->
            val result = assertIs<WeatherLoadResult.Failure>(archive.load(location, window("2025-08-04", "2025-08-08")))
            assertEquals(RetrievalError.INVALID_PROVIDER_REQUEST, result.error)
            assertEquals(CellStatus.PENDING_PUBLICATION, result.unavailable.single().status)
        }
        assertEquals(2, calls)
        for (body in listOf("not json", "[]", """{"error":false,"reason":"Parameter 'end_date' is out of allowed range from 1940-01-01 to 2025-08-05"}""", """{"error":true,"reason":"Parameter 'end_date' is out of allowed range from 2025-08-06 to 2025-08-07"}""")) {
            var attempts = 0
            withAdapters(MockEngine { attempts++; respond(body, HttpStatusCode.BadRequest) }) { _, archive ->
                assertEquals(WeatherLoadResult.Failure(RetrievalError.INVALID_PROVIDER_REQUEST), archive.load(location, window("2025-08-04", "2025-08-08")))
            }
            assertEquals(1, attempts)
        }
    }

    @Test fun plannedDuplicatesCauseOnlyOneHttpRequest() = runTest {
        var calls = 0
        val requests = BuildRetrievalWindows().execute(List(3) { WeatherRequest(location, window("2025-01-01", "2025-01-02")) }.asSequence())
        withAdapters(MockEngine { calls++; respond(body(window("2025-01-01", "2025-01-02")), HttpStatusCode.OK) }) { _, archive ->
            for (request in requests) assertIs<WeatherLoadResult.Success>(archive.load(request.location, request.window))
        }
        assertEquals(1, calls)
    }

    @Test fun recentNullsArePendingButOldNullsAreOnlyMissing() = runTest {
        withAdapters(MockEngine { request ->
            val date = requireNotNull(request.url.parameters["start_date"])
            respond(body(window(date), missing = true), HttpStatusCode.OK)
        }) { _, archive ->
            val recent = assertIs<WeatherLoadResult.Success>(archive.load(location, window("2025-08-09")))
            assertEquals(CellStatus.PENDING_PUBLICATION, recent.unavailable.single().status)
            assertNull(recent.days.single().minimumCelsius)
            val old = assertIs<WeatherLoadResult.Success>(archive.load(location, window("2025-01-01")))
            assertTrue(old.unavailable.isEmpty())
            assertEquals(CellStatus.MISSING, old.days.single().minimum.status)
        }
    }
}
