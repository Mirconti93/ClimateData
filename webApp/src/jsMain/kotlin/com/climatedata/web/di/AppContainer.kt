package com.climatedata.web.di

import com.climatedata.bootstrap.AppGraph

class AppContainer {
    private val graph = AppGraph()
    val getAppInfo = graph.getAppInfo
}
