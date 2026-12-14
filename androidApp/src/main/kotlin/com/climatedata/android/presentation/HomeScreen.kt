package com.climatedata.android.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Pure rendering boundary. No interactive controls exist in this informational slice yet.
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(state: HomeUiState, onIntent: (HomeIntent) -> Unit) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.padding(24.dp)) {
                state.info?.let { info ->
                    Text(info.name, style = MaterialTheme.typography.headlineLarge)
                    Text(info.summary)
                }
            }
        }
    }
}
