package com.climatedata.domain.model

import kotlinx.datetime.LocalDate

/** Raw submitted values, distinct from the validated domain query. */
data class ComparisonQueryInput(
    val location: Location?,
    val startDate: String?,
    val endDate: String?,
    val precedingYears: String?,
)

@ConsistentCopyVisibility
data class ComparisonQuery internal constructor(
    val location: Location,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val precedingYears: Int,
)

enum class QueryField { LOCATION, START_DATE, END_DATE, PRECEDING_YEARS }
enum class QueryValidationError {
    REQUIRED_LOCATION, REQUIRED_DATE, INVALID_DATE, INVERTED_INTERVAL,
    INVALID_HISTORY_LENGTH, FUTURE_PERIOD, MISSING_TIME_ZONE, UNSUPPORTED_TIME_ZONE,
}

sealed interface QueryValidationResult {
    data class Valid(val query: ComparisonQuery) : QueryValidationResult
    data class Invalid(val errors: Map<QueryField, QueryValidationError>) : QueryValidationResult
}
