package com.climatedata

import com.climatedata.domain.model.*
import com.climatedata.domain.usecase.BuildComparisonPlan
import com.climatedata.domain.usecase.ValidateComparisonQuery
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class ComparisonPlanTest {
    private val location = Location(3174921, "Legnano", 45.59788, 8.91506, "Europe/Rome")
    private fun plan(start: String, end: String, n: Int, now: String = "9999-12-31T12:00:00Z"): ComparisonPlan {
        val clock = object : Clock { override fun now() = Instant.parse(now) }
        val result = ValidateComparisonQuery(clock).execute(ComparisonQueryInput(location, start, end, n.toString()))
        return BuildComparisonPlan().execute(assertIs<QueryValidationResult.Valid>(result).query)
    }

    @Test fun legnanoAugustTwentyYearsProducesTwentyOneThirtyDaySeries() {
        val plan = plan("2025-08-01", "2025-08-30", 20)
        assertEquals(21, plan.seriesCount)
        assertEquals((2025 downTo 2005).toList(), plan.seriesPage(limit = 21).map { it.startYear })
        assertEquals(30, plan.positions().count())
        for (offset in 0 until plan.seriesCount) {
            val descriptor = plan.series(offset)
            val dates = descriptor.dates().toList()
            assertEquals(30, dates.size)
            assertEquals(LocalDate(2025 - offset, 8, 1), dates.first())
            assertEquals(LocalDate(2025 - offset, 8, 30), dates.last())
            assertEquals(offset == 0, descriptor.isReference)
            assertEquals(dates, plan.positions().map { plan.dateAt(offset, it) }.toList())
        }
    }

    @Test fun decemberJanuaryShiftsBothYearsAndIncludesEndpoints() {
        val plan = plan("2025-12-20", "2026-01-10", 1)
        val historical = plan.series(1)
        assertEquals(NominalDate(2024, 12, 20), historical.nominalStart)
        assertEquals(NominalDate(2025, 1, 10), historical.nominalEnd)
        assertEquals(22, historical.dates().count())
        val positions = plan.positions().toList()
        assertEquals(CalendarPosition(0, 12, 20), positions.first())
        assertEquals(CalendarPosition(1, 1, 10), positions.last())
        assertEquals(LocalDate(2025, 1, 10), plan.dateAt(1, positions.last()))
    }

    @Test fun onlyFebruary29HasEmptyNonLeapHistoricalSeries() {
        val plan = plan("2024-02-29", "2024-02-29", 4)
        val position = CalendarPosition(0, 2, 29)
        assertEquals(listOf(position), plan.positions().toList())
        assertEquals(listOf(LocalDate(2024, 2, 29)), plan.series(0).dates().toList())
        for (offset in 1..3) {
            assertEquals(NominalDate(2024 - offset, 2, 29), plan.series(offset).nominalStart)
            assertTrue(plan.series(offset).dates().none())
            assertNull(plan.dateAt(offset, position))
        }
        assertEquals(LocalDate(2020, 2, 29), plan.dateAt(4, position))
    }

    @Test fun leapDayPresentOnlyInHistoryIsStillAComparisonPosition() {
        val plan = plan("2025-02-28", "2025-03-01", 1)
        assertEquals(listOf(CalendarPosition(0, 2, 28), CalendarPosition(0, 2, 29), CalendarPosition(0, 3, 1)), plan.positions().toList())
        assertEquals(2, plan.series(0).dates().count())
        assertEquals(3, plan.series(1).dates().count())
        assertNull(plan.dateAt(0, CalendarPosition(0, 2, 29)))
        assertEquals(LocalDate(2024, 2, 29), plan.dateAt(1, CalendarPosition(0, 2, 29)))
    }

    @Test fun impossibleEndpointsDoNotClampOrLeakOutsideNominalInterval() {
        val start = plan("2024-02-29", "2024-03-02", 1).series(1)
        assertEquals(listOf(LocalDate(2023, 3, 1), LocalDate(2023, 3, 2)), start.dates().toList())
        val end = plan("2024-02-27", "2024-02-29", 1).series(1)
        assertEquals(listOf(LocalDate(2023, 2, 27), LocalDate(2023, 2, 28)), end.dates().toList())
        assertEquals(NominalDate(2023, 2, 29), end.nominalEnd)
    }

    @Test fun noLeapYearInAnySeriesDoesNotCreateFebruary29() {
        val plan = plan("2023-02-28", "2023-03-01", 1)
        assertEquals(listOf(CalendarPosition(0, 2, 28), CalendarPosition(0, 3, 1)), plan.positions().toList())
    }

    @Test fun gregorianCenturyRulesAreAppliedToAllSeries() {
        assertEquals(2, plan("1901-02-28", "1901-03-01", 1).positions().count())
        val year2000 = plan("2001-02-28", "2001-03-01", 1)
        assertEquals(LocalDate(2000, 2, 29), year2000.dateAt(1, CalendarPosition(0, 2, 29)))
        val centuryGap = plan("2103-02-28", "2103-03-01", 7)
        assertEquals(LocalDate(2096, 2, 29), centuryGap.dateAt(7, CalendarPosition(0, 2, 29)))
    }

    @Test fun multiYearKeysAreUniqueAndMapToTheCorrectYears() {
        val plan = plan("2023-12-30", "2025-01-02", 1)
        val positions = plan.positions().toList()
        assertEquals(positions.size, positions.toSet().size)
        assertTrue(CalendarPosition(1, 1, 1) in positions)
        assertTrue(CalendarPosition(2, 1, 1) in positions)
        assertEquals(LocalDate(2023, 1, 1), plan.dateAt(1, CalendarPosition(1, 1, 1)))
        assertEquals(LocalDate(2024, 1, 1), plan.dateAt(1, CalendarPosition(2, 1, 1)))
        for (offset in 0..1) {
            assertEquals(plan.series(offset).dates().toList(), positions.mapNotNull { plan.dateAt(offset, it) })
        }
    }

    @Test fun seriesOutsideProviderCoverageArePreserved() {
        val plan = plan("1940-08-01", "1940-08-02", 2)
        assertEquals(listOf(1940, 1939, 1938), plan.seriesPage(limit = 10).map { it.startYear })
        assertEquals(LocalDate(1938, 8, 1), plan.series(2).dates().first())
    }

    @Test fun singleDayIsInclusiveAndHasOnePosition() {
        val plan = plan("2025-08-01", "2025-08-01", 1)
        assertEquals(1, plan.positions().count())
        assertEquals(1, plan.series(1).dates().count())
    }

    @Test fun referenceDoesNotDependOnCurrentClock() {
        val first = plan("2025-08-01", "2025-08-30", 20, "2026-01-01T00:00:00Z")
        val later = plan("2025-08-01", "2025-08-30", 20, "2027-01-01T00:00:00Z")
        assertEquals(first.seriesPage(limit = 21), later.seriesPage(limit = 21))
        assertEquals(first.positions().toList(), later.positions().toList())
    }

    @Test fun pagesResumeWithoutDuplicatesAndIncludeFinalPartialPage() {
        val plan = plan("2025-02-27", "2025-03-02", 5)
        val all = mutableListOf<CalendarPosition>()
        var cursor: CalendarPosition? = null
        while (true) {
            val page = plan.positionPage(cursor, 2)
            if (page.isEmpty()) break
            all.addAll(page)
            cursor = page.last()
        }
        assertEquals(plan.positions().toList(), all)
        assertEquals(5, all.size)
        assertEquals(listOf(4, 5), plan.seriesPage(4, 100).map { it.offset })
        assertTrue(plan.seriesPage(plan.seriesCount, 1).isEmpty())
        assertTrue(plan.positionPage(all.last(), 1).isEmpty())
    }

    @Test fun veryLargePlansAllowSmallPagesWithoutBuildingTheCartesianProduct() {
        val plan = plan("9998-01-01", "9999-12-31", 9997)
        assertEquals(9998, plan.seriesCount)
        assertEquals(listOf(9998, 9997), plan.seriesPage(limit = 2).map { it.startYear })
        assertEquals(1, plan.series(9997).startYear)
        assertEquals(2, plan.positionPage(limit = 2).size)
        // Late cursor in a millions-of-days interval must resume directly, not scan the prefix.
        val long = plan("0002-01-01", "9999-12-31", 1)
        assertEquals(listOf(CalendarPosition(9997, 12, 31)), long.positionPage(CalendarPosition(9997, 12, 30), 2))
        assertEquals(NominalDate(9999, 12, 31), long.series(0).nominalEnd)
        assertEquals(listOf(LocalDate(9999, 12, 31)), plan("9999-12-31", "9999-12-31", 1).series(0).dates().toList())
    }

    @Test fun unionMatchesRealDatesAcrossDifferentGregorianYears() {
        for (year in listOf(1900, 1901, 2000, 2001, 2024, 2025)) {
            val plan = plan("$year-02-27", "$year-03-02", 8)
            val keys = plan.positions().toList()
            assertEquals(keys.sorted(), keys)
            assertEquals(keys.size, keys.toSet().size)
            for (offset in 0 until plan.seriesCount) {
                val dates = keys.mapNotNull { plan.dateAt(offset, it) }
                assertEquals(plan.series(offset).dates().toList(), dates)
            }
            assertTrue(keys.all { key -> (0 until plan.seriesCount).any { plan.dateAt(it, key) != null } })
        }
    }

    @Test fun sequencesCanBeReadRepeatedlyAndBoundsAreValidated() {
        val plan = plan("2025-08-01", "2025-08-02", 1)
        assertEquals(plan.positions().toList(), plan.positions().toList())
        assertFailsWith<IllegalArgumentException> { plan.series(-1) }
        assertFailsWith<IllegalArgumentException> { plan.series(2) }
        assertFailsWith<IllegalArgumentException> { plan.seriesPage(-1, 1) }
        assertFailsWith<IllegalArgumentException> { plan.seriesPage(0, 0) }
        assertFailsWith<IllegalArgumentException> { plan.positionPage(limit = 0) }
        assertFailsWith<IllegalArgumentException> { plan.positionPage(CalendarPosition(1, 1, 1), 1) }
        assertFailsWith<IllegalArgumentException> { plan.dateAt(0, CalendarPosition(0, 7, 31)) }
        assertFailsWith<IllegalArgumentException> { CalendarPosition(0, 2, 30) }
        assertFailsWith<IllegalArgumentException> { CalendarPosition(-1, 1, 1) }
    }
}
