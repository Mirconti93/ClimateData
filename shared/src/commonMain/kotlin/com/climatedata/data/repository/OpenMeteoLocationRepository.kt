package com.climatedata.data.repository

import com.climatedata.data.mapper.toLocation
import com.climatedata.data.remote.GeocodingResponseDto
import com.climatedata.data.remote.RequestScheduler
import com.climatedata.data.remote.RequestTimedOut
import com.climatedata.domain.model.LocationSearchError
import com.climatedata.domain.model.LocationSearchResult
import com.climatedata.domain.repository.LocationRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Client ownership, scheduling and timeout policy are supplied by the later application bootstrap. */
internal class OpenMeteoLocationRepository(private val client: HttpClient, private val scheduler: RequestScheduler) : LocationRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun search(name: String): LocationSearchResult {
        if (name.isBlank()) return failure(LocationSearchError.REQUIRED_NAME)
        return try {
            scheduler.execute {
            val response = client.get("https://geocoding-api.open-meteo.com/v1/search") {
                expectSuccess = false
                parameter("name", name.trim())
                parameter("count", 10)
                parameter("language", "it")
                parameter("format", "json")
            }
            when (response.status.value) {
                200 -> {
                    val dto = json.decodeFromString<GeocodingResponseDto>(response.bodyAsText())
                    require(!dto.error) { "Unexpected provider error in a successful response" }
                    LocationSearchResult.Success(dto.results.orEmpty().map { it.toLocation() })
                }
                429 -> {
                    scheduler.rateLimited(response.headers["Retry-After"])
                    failure(LocationSearchError.RATE_LIMITED)
                }
                in 400..499 -> failure(LocationSearchError.INVALID_PROVIDER_REQUEST)
                else -> failure(LocationSearchError.SERVICE)
            }
            }
        } catch (_: RequestTimedOut) {
            failure(LocationSearchError.TIMEOUT)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: HttpRequestTimeoutException) {
            currentCoroutineContext().ensureActive()
            failure(LocationSearchError.TIMEOUT)
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            failure(LocationSearchError.NETWORK)
        } catch (_: SerializationException) {
            failure(LocationSearchError.MALFORMED_RESPONSE)
        } catch (_: IllegalArgumentException) {
            failure(LocationSearchError.MALFORMED_RESPONSE)
        }
    }

    private fun failure(error: LocationSearchError) = LocationSearchResult.Failure(error)
}
