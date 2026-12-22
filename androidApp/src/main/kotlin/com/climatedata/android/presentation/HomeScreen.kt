package com.climatedata.android.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Historical sentinel remains explicit; navigation opens the current query feature without I/O here.
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(state: HomeUiState, onIntent: (HomeIntent) -> Unit, onOpenQuery: (() -> Unit)? = null) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(24.dp)) {
                state.info?.let { info ->
                    Text(info.name, style = MaterialTheme.typography.headlineLarge)
                    Text("Vertical slice iniziale — descrizione storica")
                    Text(info.summary)
                }
                if (onOpenQuery != null) {
                    Text("La ricerca è ora disponibile dal pulsante seguente.")
                    Button(onClick = onOpenQuery) { Text("Cerca una località") }
                }
            }
        }
    }
}
