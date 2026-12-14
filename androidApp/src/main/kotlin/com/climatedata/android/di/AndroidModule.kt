package com.climatedata.android.di

import com.climatedata.android.presentation.HomeViewModel
import com.climatedata.bootstrap.AppGraph
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

// Application-scoped graph; ViewModels own no shared client and never close this graph.
fun androidModule() = module {
    single { AppGraph() }
    factory { get<AppGraph>().getAppInfo }
    viewModel { HomeViewModel(get()) }
}
