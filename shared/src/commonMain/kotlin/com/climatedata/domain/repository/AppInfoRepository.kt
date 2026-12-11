package com.climatedata.domain.repository

import com.climatedata.domain.model.AppInfo

interface AppInfoRepository {
    fun getInfo(): AppInfo
}
