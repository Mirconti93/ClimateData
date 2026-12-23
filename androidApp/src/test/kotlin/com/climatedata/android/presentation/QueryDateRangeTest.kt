package com.climatedata.android.presentation

import com.climatedata.domain.model.QueryField
import com.climatedata.domain.model.QueryValidationError
import java.util.TimeZone
import kotlin.test.*
import org.junit.Test

class QueryDateRangeTest {
    @Test fun calendarDaysUseUtcRegardlessOfDeviceZone() {
        val previous = TimeZone.getDefault()
        try {
            for (zone in listOf("Pacific/Honolulu", "Pacific/Kiritimati", "Europe/Rome")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                for (day in listOf("2024-02-29", "2025-03-30", "2025-10-26", "2025-12-31")) {
                    assertEquals(day, calendarDate(requireNotNull(calendarMillis(day))))
                }
                assertEquals(0L, calendarMillis("1970-01-01"))
            }
        } finally { TimeZone.setDefault(previous) }
        assertNull(calendarMillis(""))
        assertNull(calendarMillis("2025-02-30"))
    }

    @Test fun calendarCoversEntireDomainYearRange() {
        assertEquals(1..9999, CALENDAR_YEARS)
        for (day in listOf("0001-01-01", "1582-10-10", "1900-01-01", "2101-01-01", "9999-12-31")) {
            assertEquals(day, calendarDate(requireNotNull(calendarMillis(day))))
        }
        assertNull(calendarMillis("0000-01-01"))
        assertNull(calendarMillis("+10000-01-01"))
    }

    @Test fun singleDayRangeAndUnsentResultsRemainIndependent() {
        val state = ClimateUiState(draft = ClimateDraft(startDate = "2025-01-01", endDate = "2025-01-03"))
        val result = ClimateReducer.reduce(state, ClimateMessage.DateRangeSelected("2024-02-29", "2024-02-29"))
        assertEquals("2024-02-29", result.draft.startDate)
        assertEquals(result.draft.startDate, result.draft.endDate)
        assertEquals(state.submittedQuery, result.submittedQuery)
        assertEquals(state.comparisonId, result.comparisonId)
        assertEquals(state.snapshot, result.snapshot)
    }

    @Test fun invalidCalendarInputsAreNotNormalized() {
        for (day in listOf("2025-02-29", "1900-02-29", "2024-04-31", "2024-2-01", "2024-01-01T00:00")) {
            assertNull(calendarMillis(day))
        }
        assertNotNull(calendarMillis("2000-02-29"))
    }

    @Test fun selectingRangePreservesAllNonDateDraftFields() {
        val state = ClimateUiState(draft = ClimateDraft(searchName = "Legnano", precedingYears = "8"), searchId = 42)
        val result = ClimateReducer.reduce(state, ClimateMessage.DateRangeSelected("2024-12-31", "2025-01-02"))
        assertEquals(state.draft.searchName, result.draft.searchName)
        assertEquals(state.draft.precedingYears, result.draft.precedingYears)
        assertEquals(state.searchId, result.searchId)
    }

    @Test fun rangeSelectionUpdatesBothDatesAndClearsOnlyDateErrors() {
        val state = ClimateUiState(errors = mapOf(
            QueryField.START_DATE to QueryValidationError.REQUIRED_DATE,
            QueryField.END_DATE to QueryValidationError.INVERTED_INTERVAL,
            QueryField.LOCATION to QueryValidationError.REQUIRED_LOCATION))
        val result = ClimateReducer.reduce(state, ClimateMessage.DateRangeSelected("2024-02-29", "2024-03-02"))
        assertEquals("2024-02-29", result.draft.startDate)
        assertEquals("2024-03-02", result.draft.endDate)
        assertEquals(mapOf(QueryField.LOCATION to QueryValidationError.REQUIRED_LOCATION), result.errors)
        assertEquals(state.draft.precedingYears, result.draft.precedingYears)
    }
}
