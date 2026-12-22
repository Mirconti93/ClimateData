package com.climatedata.domain.usecase

import com.climatedata.domain.model.LocationSearchError
import com.climatedata.domain.model.LocationSearchResult
import com.climatedata.domain.repository.LocationRepository

class SearchLocations(private val repository: LocationRepository) {
    suspend fun execute(name: String): LocationSearchResult {
        val query = name.trim()
        return if (query.isEmpty()) LocationSearchResult.Failure(LocationSearchError.REQUIRED_NAME)
        else repository.search(query)
    }
}
