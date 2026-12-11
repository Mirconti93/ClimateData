package com.climatedata.bootstrap

import com.climatedata.data.repository.LocalAppInfoRepository
import com.climatedata.domain.usecase.GetAppInfo

/** Composition root senza risorse esterne né stato di presentation. */
class AppGraph {
    val getAppInfo: GetAppInfo = GetAppInfo(LocalAppInfoRepository())
}
