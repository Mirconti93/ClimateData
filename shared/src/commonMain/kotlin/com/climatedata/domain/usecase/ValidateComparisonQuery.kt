package com.climatedata.domain.usecase

import com.climatedata.domain.model.ComparisonQuery
import com.climatedata.domain.model.ComparisonQueryInput
import com.climatedata.domain.model.QueryField
import com.climatedata.domain.model.QueryValidationError
import com.climatedata.domain.model.QueryValidationResult
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Pure validation: no repository dependency and no weather request on invalid input. */
class ValidateComparisonQuery(private val clock: Clock) {
    fun execute(input: ComparisonQueryInput): QueryValidationResult {
        val errors = mutableMapOf<QueryField, QueryValidationError>()
        fun date(raw: String?, field: QueryField): LocalDate? {
            if (raw.isNullOrBlank()) {
                errors[field] = QueryValidationError.REQUIRED_DATE
                return null
            }
            val text = raw.trim()
            val parsed = if (ISO_DATE.matches(text)) {
                try { LocalDate.parse(text) } catch (_: IllegalArgumentException) { null }
            } else null
            if (parsed == null || parsed.year !in 1..9999) {
                errors[field] = QueryValidationError.INVALID_DATE
                return null
            }
            return parsed
        }
        val start = date(input.startDate, QueryField.START_DATE)
        val end = date(input.endDate, QueryField.END_DATE)
        if (start != null && end != null && end < start) {
            errors[QueryField.END_DATE] = QueryValidationError.INVERTED_INTERVAL
        }
        val nText = input.precedingYears?.trim()?.trimStart('0')
        // Bound textual parsing before converting or allocating any historical series.
        val n = if (nText != null && nText.length in 1..4 && nText.all { it in '0'..'9' }) {
            nText.toIntOrNull()
        } else null
        if (n == null || n <= 0 || (start != null && n >= start.year)) {
            errors[QueryField.PRECEDING_YEARS] = QueryValidationError.INVALID_HISTORY_LENGTH
        }
        val location = input.location
        val zone = if (location == null) {
            errors[QueryField.LOCATION] = QueryValidationError.REQUIRED_LOCATION
            null
        } else if (location.timeZoneId.isNullOrBlank()) {
            errors[QueryField.LOCATION] = QueryValidationError.MISSING_TIME_ZONE
            null
        } else {
            try { TimeZone.of(location.timeZoneId) } catch (_: IllegalArgumentException) {
                errors[QueryField.LOCATION] = QueryValidationError.UNSUPPORTED_TIME_ZONE
                null
            }
        }
        if (zone != null && end != null && QueryField.END_DATE !in errors) {
            val today = clock.now().toLocalDateTime(zone).date
            if (end > today) errors[QueryField.END_DATE] = QueryValidationError.FUTURE_PERIOD
        }
        if (errors.isNotEmpty()) return QueryValidationResult.Invalid(errors.toMap())
        return QueryValidationResult.Valid(ComparisonQuery(
            location = requireNotNull(location), startDate = requireNotNull(start),
            endDate = requireNotNull(end), precedingYears = requireNotNull(n),
        ))
    }

    private companion object { val ISO_DATE = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}") }
}
