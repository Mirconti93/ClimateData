package com.climatedata.domain.model

/** Empty success is distinct from a failed lookup; presentation owns user-facing text. */
sealed interface LocationSearchResult {
    data class Success(val locations: List<Location>) : LocationSearchResult
    data class Failure(val error: LocationSearchError) : LocationSearchResult
}

enum class LocationSearchError {
    REQUIRED_NAME, NETWORK, TIMEOUT, RATE_LIMITED, SERVICE, INVALID_PROVIDER_REQUEST, MALFORMED_RESPONSE,
}
