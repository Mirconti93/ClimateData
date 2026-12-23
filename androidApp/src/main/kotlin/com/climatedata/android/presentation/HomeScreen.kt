package com.climatedata.android.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Secondary technical information; the historical sentinel remains available without I/O.
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(state: HomeUiState, onIntent: (HomeIntent) -> Unit, onOpenQuery: (() -> Unit)? = null) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(24.dp).semantics { testTagsAsResourceId = true }) {
                Text("Informazioni tecniche", Modifier.testTag("information_title"))
                state.info?.let { info ->
                    Text(info.name, style = MaterialTheme.typography.headlineLarge)
                    Text("Vertical slice iniziale — descrizione storica")
                    Text(info.summary)
                }
                if (onOpenQuery != null) {
                    Button(onClick = onOpenQuery, modifier = Modifier.testTag("information_return")) { Text("Torna alla ricerca") }
                }
            }
        }
    }
}
