package com.climatedata

import com.climatedata.data.repository.OpenMeteoLocationRepository
import com.climatedata.data.remote.RequestScheduler
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.LocationRepository
import com.climatedata.domain.usecase.SearchLocations
import com.climatedata.domain.usecase.ValidateComparisonQuery
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.*
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant

class GeocodingContractTest {
    private val first = """{"id":3174921,"name":"Legnano","latitude":45.59788,"longitude":8.91506,"timezone":"Europe/Rome","admin1":"Lombardia","country":"Italia"}"""
    private val second = """{"id":42,"name":"Legnano","latitude":-12.5,"longitude":130.25,"timezone":"Australia/Darwin","admin1":"Northern Territory","country":"Australia"}"""
    private val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }

    private suspend fun withEngine(engine: MockEngine, block: suspend (SearchLocations, OpenMeteoLocationRepository) -> Unit) {
        val confined = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(requireNotNull(currentCoroutineContext()[TestCoroutineScheduler]))
            engine.config.requestHandlers.forEach { addHandler(it) }
        })
        val client = HttpClient(confined) { expectSuccess = true }
        try {
            var ticks = 0L
            val repository = OpenMeteoLocationRepository(client, RequestScheduler(nowMillis = { ticks }, wait = { ticks += it }))
            block(SearchLocations(repository), repository)
        } finally {
            client.close()
            confined.close()
            engine.close()
        }
    }

    private suspend fun withBody(body: String, status: HttpStatusCode = HttpStatusCode.OK, block: suspend (SearchLocations, OpenMeteoLocationRepository) -> Unit) =
        withEngine(MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }, block)

    @Test fun exactEncodedRequestPreservesSpecialCharacters() = runTest {
        val query = "L'Aquila & São Paulo/+? 雪"
        var calls = 0
        withEngine(MockEngine { request ->
            calls++
            assertEquals(HttpMethod.Get, request.method)
            assertEquals(URLProtocol.HTTPS, request.url.protocol)
            assertEquals("geocoding-api.open-meteo.com", request.url.host)
            assertEquals("/v1/search", request.url.encodedPath)
            assertEquals(setOf("name", "count", "language", "format"), request.url.parameters.names())
            assertEquals(listOf(query), request.url.parameters.getAll("name"))
            assertEquals("10", request.url.parameters["count"])
            assertEquals("it", request.url.parameters["language"])
            assertEquals("json", request.url.parameters["format"])
            respond("{}", HttpStatusCode.OK)
        }) { search, _ -> assertEquals(LocationSearchResult.Success(emptyList()), search.execute("  $query  ")) }
        assertEquals(1, calls)
    }

    @Test fun homonymsPreserveOrderContextAndSelectedCoordinates() = runTest {
        withBody("""{"results":[$first,$second],"generationtime_ms":0.7}""") { search, _ ->
            val locations = assertIs<LocationSearchResult.Success>(search.execute("Legnano")).locations
            assertEquals(listOf(3174921L, 42L), locations.map { it.id })
            assertEquals(Location(3174921, "Legnano", 45.59788, 8.91506, "Europe/Rome", "Lombardia", "Italia"), locations.first())
            for (selected in locations) {
                val valid = ValidateComparisonQuery(clock).execute(ComparisonQueryInput(selected, "2025-08-01", "2025-08-30", "20"))
                assertEquals(selected, assertIs<QueryValidationResult.Valid>(valid).query.location)
            }
            assertEquals(-12.5, locations[1].latitude)
            assertEquals(130.25, locations[1].longitude)
        }
    }

    @Test fun everyReturnedResultIsPreservedWithoutLocalLimitOrDeduplication() = runTest {
        withBody("""{"results":[${List(12) { first }.joinToString(",") }]}""") { search, _ ->
            assertEquals(12, assertIs<LocationSearchResult.Success>(search.execute("Legnano")).locations.size)
        }
    }

    @Test fun blankInputNeverCallsRepositoryOrHttp() = runTest {
        var repositoryCalls = 0
        val search = SearchLocations(object : LocationRepository {
            override suspend fun search(name: String): LocationSearchResult {
                repositoryCalls++
                error("Blank input reached repository")
            }
        })
        for (text in listOf("", " ", "\n\t")) assertEquals(LocationSearchResult.Failure(LocationSearchError.REQUIRED_NAME), search.execute(text))
        assertEquals(0, repositoryCalls)
        var httpCalls = 0
        withEngine(MockEngine { httpCalls++; error("Blank input reached HTTP") }) { _, repository ->
            assertEquals(LocationSearchResult.Failure(LocationSearchError.REQUIRED_NAME), repository.search(" "))
        }
        assertEquals(0, httpCalls)
    }

    @Test fun absentNullAndEmptyResultsAreSuccessfulNoMatches() = runTest {
        for (body in listOf("{}", """{"results":null}""", """{"results":[]}""")) {
            withBody(body) { search, _ -> assertEquals(LocationSearchResult.Success(emptyList()), search.execute("unknown")) }
        }
    }

    @Test fun optionalContextIsNotInventedAndUnknownFieldsAreIgnored() = runTest {
        withBody("""{"results":[{"id":1,"name":"Equator","latitude":0,"longitude":0,"timezone":"UTC","extra":"ignored"}]}""") { search, _ ->
            val result = assertIs<LocationSearchResult.Success>(search.execute("Equator")).locations.single()
            assertEquals(Location(1, "Equator", 0.0, 0.0, "UTC"), result)
            assertNull(result.region)
            assertNull(result.country)
        }
    }

    @Test fun missingOrUnusableTimeZonesRemainSelectableButPreventWeatherSubmission() = runTest {
        for (zone in listOf("", " ", "Not/AZone", null)) {
            val body = """{"results":[{"id":1,"name":"Place","latitude":1,"longitude":2${if (zone == null) "" else ",\"timezone\":\"$zone\""}}]}"""
            withBody(body) { search, _ ->
                val selected = assertIs<LocationSearchResult.Success>(search.execute("Place")).locations.single()
                assertEquals(zone, selected.timeZoneId)
                val invalid = assertIs<QueryValidationResult.Invalid>(ValidateComparisonQuery(clock).execute(ComparisonQueryInput(selected, "2025-08-01", "2025-08-02", "1")))
                assertEquals(if (zone.isNullOrBlank()) QueryValidationError.MISSING_TIME_ZONE else QueryValidationError.UNSUPPORTED_TIME_ZONE, invalid.errors[QueryField.LOCATION])
            }
        }
    }

    @Test fun networkFailureIsNotAnEmptySuccess() = runTest {
        withEngine(MockEngine { throw IOException("offline") }) { search, _ ->
            assertEquals(LocationSearchResult.Failure(LocationSearchError.NETWORK), search.execute("Legnano"))
        }
    }

    @Test fun requestTimeoutIsDistinctFromNetworkFailure() = runTest {
        withEngine(MockEngine { request -> throw HttpRequestTimeoutException(request) }) { search, _ ->
            assertEquals(LocationSearchResult.Failure(LocationSearchError.TIMEOUT), search.execute("Legnano"))
        }
    }

    @Test fun cancellationIsPropagatedNotConvertedToFailure() = runTest {
        withEngine(MockEngine { throw CancellationException("cancel lookup") }) { search, _ ->
            assertFailsWith<CancellationException> { search.execute("Legnano") }
        }
    }

    @Test fun httpFailuresAreTypedEvenWithExpectSuccessEnabled() = runTest {
        for ((code, error) in listOf(400 to LocationSearchError.INVALID_PROVIDER_REQUEST, 429 to LocationSearchError.RATE_LIMITED, 500 to LocationSearchError.SERVICE, 503 to LocationSearchError.SERVICE)) {
            withBody("untrusted error text", HttpStatusCode.fromValue(code)) { search, _ ->
                assertEquals(LocationSearchResult.Failure(error), search.execute("Legnano"))
            }
        }
    }

    @Test fun malformedPayloadsAreFailuresNotNoMatches() = runTest {
        for (body in listOf("not json", "[]", "null", """{"error":true,"reason":"bad query"}""", """{"results":[{"id":1,"name":"x","latitude":NaN,"longitude":0}]}""", """{"results":[{"id":1,"name":"x","latitude":0,"longitude":1e999}]}""", """{"results":[{"id":1,"name":"x","longitude":0}]}""", """{"results":[{"id":1,"name":"x","latitude":0,"longitude":0,"timezone":3}]}""",  """{"results":{}}""", """{"results":[{}]}""", """{"results":[{"id":1,"name":"x","latitude":91,"longitude":0}]}""", """{"results":[{"id":1,"name":"x","latitude":0,"longitude":181}]}""", """{"results":[{"id":1,"name":" ","latitude":0,"longitude":0}]}""")) {
            withBody(body) { search, _ -> assertEquals(LocationSearchResult.Failure(LocationSearchError.MALFORMED_RESPONSE), search.execute("Place"), body) }
        }
    }

    @Test fun malformedResultDoesNotSilentlyFilterTheOtherResults() = runTest {
        withBody("""{"results":[$first,{}]}""") { search, _ ->
            assertEquals(LocationSearchResult.Failure(LocationSearchError.MALFORMED_RESPONSE), search.execute("Legnano"))
        }
    }
}
