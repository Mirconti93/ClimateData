package com.climatedata.data.repository

import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.repository.AppInfoRepository

internal class LocalAppInfoRepository : AppInfoRepository {
    override fun getInfo() = AppInfo(
        name = "ClimateData",
        summary = "Confronta il meteo giornaliero con gli anni precedenti. " +
            "La ricerca delle località e i dati Open-Meteo non sono ancora disponibili."
    )
}
