package com.climatedata.domain.usecase

import com.climatedata.domain.model.ComparisonPlan
import com.climatedata.domain.model.ComparisonQuery

/** Calendar-only planning: no Clock, I/O or provider-coverage filtering. */
class BuildComparisonPlan {
    fun execute(query: ComparisonQuery): ComparisonPlan {
        require(query.startDate.year in 1..9999 && query.endDate.year in 1..9999)
        require(query.startDate <= query.endDate)
        require(query.precedingYears in 1 until query.startDate.year)
        return ComparisonPlan(query)
    }
}
