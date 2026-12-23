package com.climatedata.domain.usecase

import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Stateless per invocation; transport scheduling remains the injected repository's responsibility. */
class GetWeatherComparison(private val repository: WeatherRepository) {
    suspend fun execute(query: ComparisonQuery, onUpdate: suspend (ComparisonSnapshot) -> Unit = {}): ComparisonSnapshot {
        val plan = BuildComparisonPlan().execute(query)
        val requests = (0 until plan.seriesCount).asSequence().mapNotNull { offset ->
            plan.series(offset).actualBoundsOrNull()?.let { WeatherRequest(query.location, WeatherWindow(it.start, it.endInclusive)) }
        }
        val windows = BuildRetrievalWindows().execute(requests).map { ComparisonWindow(it) }.toList()
        return run(ComparisonSnapshot(query, plan, windows, false), onUpdate)
    }

    /** Takes no draft query: retry always belongs to the original submitted parameters. */
    suspend fun retry(previous: ComparisonSnapshot, onUpdate: suspend (ComparisonSnapshot) -> Unit = {}): ComparisonSnapshot =
        run(previous, onUpdate)

    private suspend fun run(previous: ComparisonSnapshot, onUpdate: suspend (ComparisonSnapshot) -> Unit): ComparisonSnapshot {
        val state = previous.windows.map { it.copy(loading = false) }.toMutableList()
        val pending = state.indices.filter { state[it].result == null || state[it].result is WeatherLoadResult.Failure }
        val gate = Mutex()
        var cursor = 0
        var snapshot = previous.copy(windows = state.toList(), isLoading = pending.isNotEmpty())
        currentCoroutineContext().ensureActive()
        onUpdate(snapshot)
        if (pending.isEmpty()) return snapshot
        coroutineScope {
            List(minOf(2, pending.size)) {
                async {
                    while (true) {
                        val next = gate.withLock {
                            currentCoroutineContext().ensureActive()
                            if (cursor == pending.size) null
                            else {
                                val index = pending[cursor++]
                                state[index] = state[index].copy(loading = true)
                                snapshot = previous.copy(windows = state.toList(), isLoading = true)
                                onUpdate(snapshot)
                                index to state[index].request
                            }
                        } ?: break
                        val result = freeze(repository.load(next.second.location, next.second.window))
                        gate.withLock {
                            currentCoroutineContext().ensureActive()
                            val accepted = if (result is WeatherLoadResult.Success) {
                                try {
                                    // Validate metadata against successful windows before publishing it.
                                    previous.copy(windows = state.mapIndexed { index, window ->
                                        if (index == next.first) window.copy(result = result) else window
                                    }).metricDescriptors
                                    result
                                } catch (_: IllegalArgumentException) {
                                    WeatherLoadResult.Failure(RetrievalError.MALFORMED_RESPONSE)
                                }
                            } else result
                            state[next.first] = state[next.first].copy(result = accepted, loading = false)
                            snapshot = previous.copy(windows = state.toList(), isLoading = true)
                            onUpdate(snapshot)
                        }
                    }
                }
            }.awaitAll()
        }
        currentCoroutineContext().ensureActive()
        snapshot = previous.copy(windows = state.toList(), isLoading = false)
        onUpdate(snapshot)
        return snapshot
    }

    private fun freeze(result: WeatherLoadResult): WeatherLoadResult = when (result) {
        is WeatherLoadResult.Success -> result.copy(days = result.days.toList(), unavailable = result.unavailable.toList(), metricDescriptors = result.metricDescriptors.toList())
        is WeatherLoadResult.Failure -> result.copy(unavailable = result.unavailable.toList())
        is WeatherLoadResult.Unavailable -> result.copy(windows = result.windows.toList())
    }
}
