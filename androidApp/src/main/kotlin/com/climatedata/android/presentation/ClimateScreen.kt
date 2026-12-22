package com.climatedata.android.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.climatedata.domain.model.*

fun locationLabel(location: Location): String = listOfNotNull(location.name, location.region?.takeIf { it.isNotBlank() },
    location.country?.takeIf { it.isNotBlank() }).joinToString(" · ")

fun queryErrorText(error: QueryValidationError): String = when (error) {
    QueryValidationError.REQUIRED_LOCATION -> "Seleziona una località dai risultati."
    QueryValidationError.REQUIRED_DATE -> "Inserisci una data completa di anno."
    QueryValidationError.INVALID_DATE -> "Data non valida: usa AAAA-MM-GG."
    QueryValidationError.INVERTED_INTERVAL -> "La data finale precede quella iniziale."
    QueryValidationError.INVALID_HISTORY_LENGTH -> "Inserisci un numero intero positivo di anni compatibile con le date."
    QueryValidationError.FUTURE_PERIOD -> "La data finale è futura nella località selezionata."
    QueryValidationError.MISSING_TIME_ZONE -> "Fuso orario della località assente: seleziona un altro risultato."
    QueryValidationError.UNSUPPORTED_TIME_ZONE -> "Fuso orario della località non supportato: seleziona un altro risultato."
}

private fun searchErrorText(error: LocationSearchError): String = when (error) {
    LocationSearchError.REQUIRED_NAME -> "Inserisci il nome di una località."
    LocationSearchError.NETWORK -> "Ricerca non riuscita. Controlla la connessione e riprova."
    LocationSearchError.TIMEOUT -> "La ricerca ha impiegato troppo tempo. Riprova."
    LocationSearchError.RATE_LIMITED -> "Limite temporaneo del servizio. Riprova più tardi."
    LocationSearchError.SERVICE, LocationSearchError.INVALID_PROVIDER_REQUEST, LocationSearchError.MALFORMED_RESPONSE -> "Ricerca non riuscita. Riprova."
}

@Composable
private fun QueryInput(tag: String, label: String, value: String, error: String?, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard), isError = error != null,
        supportingText = { if (error != null) Text(error, Modifier.testTag("${tag}_error")) },
        modifier = Modifier.fillMaxWidth().testTag(tag))
}

/** Pure renderer; all I/O, validation and state changes flow through intents and use cases. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun ClimateScreen(state: ClimateUiState, onIntent: (ClimateIntent) -> Unit, onBack: (() -> Unit)? = null) {
    val uriHandler = LocalUriHandler.current
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ricerca e parametri", style = MaterialTheme.typography.headlineSmall)
                if (onBack != null) TextButton(onClick = onBack) { Text("Informazioni tecniche") }
                QueryInput("query_search", "Località da cercare", state.draft.searchName, null) { onIntent(ClimateIntent.EditSearch(it)) }
                Button(onClick = { onIntent(ClimateIntent.Search) }, modifier = Modifier.testTag("query_search_submit")) { Text("Cerca località") }
                val message = when (state.searchStatus) {
                    LocationSearchStatus.LOADING -> "Ricerca in corso…"
                    LocationSearchStatus.EMPTY -> "Nessuna località trovata."
                    LocationSearchStatus.ERROR -> state.searchError?.let(::searchErrorText)
                    else -> null
                }
                if (message != null) Text(message, Modifier.testTag("query_search_message").semantics { liveRegion = LiveRegionMode.Polite })
                state.locations.forEachIndexed { index, location ->
                    OutlinedButton(onClick = { onIntent(ClimateIntent.SelectLocation(location)) }, modifier = Modifier.fillMaxWidth().testTag("query_location_$index")) {
                        Text(locationLabel(location))
                    }
                }
                Text(state.draft.location?.let { "Selezionata: ${locationLabel(it)}" } ?: "Nessuna località selezionata", Modifier.testTag("query_selected"))
                state.errors[QueryField.LOCATION]?.let { Text(queryErrorText(it), Modifier.testTag("query_location_error"), color = MaterialTheme.colorScheme.error) }
                QueryInput("query_start", "Data iniziale (AAAA-MM-GG)", state.draft.startDate, state.errors[QueryField.START_DATE]?.let(::queryErrorText)) { onIntent(ClimateIntent.EditStart(it)) }
                QueryInput("query_end", "Data finale (AAAA-MM-GG)", state.draft.endDate, state.errors[QueryField.END_DATE]?.let(::queryErrorText)) { onIntent(ClimateIntent.EditEnd(it)) }
                QueryInput("query_years", "Anni precedenti (escluso riferimento)", state.draft.precedingYears, state.errors[QueryField.PRECEDING_YEARS]?.let(::queryErrorText), KeyboardType.Number) { onIntent(ClimateIntent.EditYears(it)) }
                Button(onClick = { onIntent(ClimateIntent.Submit) }, modifier = Modifier.testTag("query_submit")) { Text("Confronta") }
                state.submittedQuery?.let { query ->
                    Text("Query inviata: ${locationLabel(query.location)}, ${query.startDate} – ${query.endDate}, ${query.precedingYears} anni precedenti.", Modifier.testTag("query_validated"))
                }
                ComparisonResults(state, onIntent, uriHandler::openUri)
            }
        }
    }
}
