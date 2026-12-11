package com.climatedata.web.presentation

import com.climatedata.domain.usecase.GetAppInfo

data class HomeState(val title: String, val description: String)

fun homeState(getAppInfo: GetAppInfo): HomeState {
    val info = getAppInfo.execute()
    return HomeState(info.name, info.summary)
}
