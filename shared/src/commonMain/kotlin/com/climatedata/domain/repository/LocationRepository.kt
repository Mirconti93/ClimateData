package com.climatedata.domain.repository

import com.climatedata.domain.model.LocationSearchResult

interface LocationRepository {
    suspend fun search(name: String): LocationSearchResult
}
