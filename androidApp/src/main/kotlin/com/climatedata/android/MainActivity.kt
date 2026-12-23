package com.climatedata.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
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
            var infoVisible by rememberSaveable { mutableStateOf(false) }
            BackHandler(enabled = infoVisible) { infoVisible = false }
            if (infoVisible) {
                val state by model.state.collectAsStateWithLifecycle()
                HomeScreen(state, model::onIntent, onOpenQuery = { infoVisible = false })
            } else {
                val state by climate.state.collectAsStateWithLifecycle()
                ClimateScreen(state, climate::onIntent, onBack = { infoVisible = true })
            }
        }
    }
}
