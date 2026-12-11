package com.climatedata.android.di

import com.climatedata.bootstrap.AppGraph
import com.climatedata.domain.usecase.GetAppInfo

class AppContainer {
    private val graph = AppGraph()
    val getAppInfo: GetAppInfo = graph.getAppInfo
}
