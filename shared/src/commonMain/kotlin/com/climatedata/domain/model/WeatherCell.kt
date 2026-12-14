package com.climatedata.domain.model

enum class CellStatus { AVAILABLE, MISSING, NOT_APPLICABLE, OUT_OF_COVERAGE, PENDING_PUBLICATION, FAILED }
enum class RetrievalError { NETWORK, TIMEOUT, RATE_LIMITED, SERVICE, MALFORMED_RESPONSE, INVALID_PROVIDER_REQUEST }

/** A valid zero is AVAILABLE; a nonexistent day and an absent measurement are distinct. */
data class WeatherCell<T : Any>(
    val status: CellStatus,
    val value: T? = null,
    val error: RetrievalError? = null,
) {
    init {
        require((status == CellStatus.AVAILABLE) == (value != null))
        require((status == CellStatus.FAILED) == (error != null))
    }

    companion object {
        fun <T : Any> measurement(value: T?): WeatherCell<T> =
            if (value == null) WeatherCell(CellStatus.MISSING) else WeatherCell(CellStatus.AVAILABLE, value)
    }
}
