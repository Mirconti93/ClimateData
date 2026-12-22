package com.climatedata.android.di

import com.climatedata.android.presentation.HomeViewModel
import com.climatedata.android.presentation.ClimateViewModel
import com.climatedata.bootstrap.AppGraph
import com.climatedata.bootstrap.AndroidAppGraph
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.dsl.onClose

// Application-scoped graph; ViewModels own no shared client and never close this graph.
fun androidModule(graphFactory: () -> AppGraph = { AndroidAppGraph.create() }) = module {
    single { graphFactory() } onClose { it?.close() }
    factory { get<AppGraph>().getAppInfo }
    factory { get<AppGraph>().searchLocations }
    factory { get<AppGraph>().validateComparisonQuery }
    factory { get<AppGraph>().getWeatherComparison }
    viewModel { HomeViewModel(get()) }
    viewModel { ClimateViewModel(get(), get(), get()) }
}
