package com.climatedata.android.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.climatedata.domain.model.QueryField

internal val CALENDAR_YEARS = 1..9999

// Material date pickers encode calendar days at midnight UTC, not in the device time zone.
internal fun calendarMillis(date: String): Long? = runCatching {
    LocalDate.parse(date).also { require(it.year in CALENDAR_YEARS) }.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
}.getOrNull()

internal fun calendarDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate().toString()

private fun displayDate(date: String): String = runCatching {
    LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}.getOrDefault(date)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun QueryDateRangePicker(state: ClimateUiState, onIntent: (ClimateIntent) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var restoreFocus by rememberSaveable { mutableStateOf(false) }
    val openerFocus = remember { FocusRequester() }
    LaunchedEffect(open) {
        if (!open && restoreFocus) { openerFocus.requestFocus(); restoreFocus = false }
    }
    OutlinedButton(onClick = { restoreFocus = true; open = true },
        modifier = Modifier.fillMaxWidth().focusProperties { canFocus = true }
            .focusRequester(openerFocus).testTag("query_date_range")) {
        Text(if (state.draft.startDate.isBlank() || state.draft.endDate.isBlank()) "Seleziona intervallo di date"
            else "${displayDate(state.draft.startDate)} – ${displayDate(state.draft.endDate)}")
    }
    listOf(QueryField.START_DATE to "query_start_error", QueryField.END_DATE to "query_end_error").forEach { (field, tag) ->
        state.errors[field]?.let { Text(queryErrorText(it), Modifier.testTag(tag), color = MaterialTheme.colorScheme.error) }
    }
    if (open) {
        val start = calendarMillis(state.draft.startDate)
        val end = calendarMillis(state.draft.endDate)?.takeIf { start != null && it >= start }
        val picker = rememberDateRangePickerState(initialSelectedStartDateMillis = start,
            initialSelectedEndDateMillis = end, yearRange = CALENDAR_YEARS)
        Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).semantics { testTagsAsResourceId = true }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { open = false }, modifier = Modifier.testTag("query_date_range_cancel")) { Text("Annulla") }
                        TextButton(enabled = picker.selectedStartDateMillis != null && picker.selectedEndDateMillis != null,
                            onClick = {
                                val selectedStart = picker.selectedStartDateMillis
                                val selectedEnd = picker.selectedEndDateMillis
                                if (selectedStart != null && selectedEnd != null) {
                                    onIntent(ClimateIntent.SelectDateRange(calendarDate(selectedStart), calendarDate(selectedEnd)))
                                    open = false
                                }
                            }, modifier = Modifier.testTag("query_date_range_confirm")) { Text("Conferma") }
                    }
                    DateRangePicker(state = picker, modifier = Modifier.fillMaxWidth().weight(1f).testTag("query_date_range_calendar"),
                        title = { Text("Seleziona intervallo", Modifier.padding(16.dp)) }, showModeToggle = false)
                }
            }
        }
    }
}
