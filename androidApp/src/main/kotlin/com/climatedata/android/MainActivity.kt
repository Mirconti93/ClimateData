package com.climatedata.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.climatedata.android.presentation.HomeScreen
import com.climatedata.android.presentation.ClimateScreen
import com.climatedata.android.presentation.ClimateViewModel
import com.climatedata.android.presentation.HomeViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val model: HomeViewModel by viewModel()
    private val climate: ClimateViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var queryVisible by rememberSaveable { mutableStateOf(false) }
            if (queryVisible) {
                val state by climate.state.collectAsStateWithLifecycle()
                ClimateScreen(state, climate::onIntent, onBack = { queryVisible = false })
            } else {
                val state by model.state.collectAsStateWithLifecycle()
                HomeScreen(state, model::onIntent, onOpenQuery = { queryVisible = true })
            }
        }
    }
}
