package com.climatedata.domain.usecase

import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.repository.AppInfoRepository

class GetAppInfo(private val repository: AppInfoRepository) {
    fun execute(): AppInfo = repository.getInfo()
}
