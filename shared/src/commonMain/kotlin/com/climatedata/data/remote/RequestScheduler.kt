package com.climatedata.data.remote

import kotlin.time.Clock
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

internal class RequestTimedOut : Exception()

/** One instance per application graph, shared by BOTH provider adapters. */
internal class RequestScheduler(
    private val nowMillis: (() -> Long)? = null,
    private val wait: suspend (Long) -> Unit = { delay(it) },
    private val clock: Clock = Clock.System,
) {
    private val origin = TimeSource.Monotonic.markNow()
    private val slots = Semaphore(2)
    private val gate = Mutex()
    private var nextStart = 0L
    private var pausedUntil = 0L
    private fun now() = nowMillis?.invoke() ?: origin.elapsedNow().inWholeMilliseconds
    private fun plus(a: Long, b: Long) = if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
    private data class Completed<T>(val value: T)

    suspend fun <T> execute(block: suspend () -> T): T = slots.withPermit {
        while (true) {
            val remaining = gate.withLock {
                val current = now()
                val remaining = maxOf(nextStart, pausedUntil) - current
                if (remaining <= 0) nextStart = plus(current, 1000)
                remaining
            }
            if (remaining <= 0) break
            wait(remaining) // Never hold the gate: an in-flight 429 must extend this wait.
        }
        val result = withTimeoutOrNull(30_000) { Completed(block()) } ?: throw RequestTimedOut()
        result.value
    }

    suspend fun rateLimited(retryAfter: String?) {
        val duration = retryDelay(retryAfter)
        gate.withLock { pausedUntil = maxOf(pausedUntil, plus(now(), duration)) }
    }

    private fun retryDelay(header: String?): Long {
        val text = header?.trim() ?: return 1000
        if (text.isNotEmpty() && text.all { it in '0'..'9' }) {
            val seconds = text.toLongOrNull() ?: return Long.MAX_VALUE
            return if (seconds > Long.MAX_VALUE / 1000) Long.MAX_VALUE else seconds * 1000
        }
        // IMF-fixdate, the current HTTP-date format. Invalid headers get the local minimum pause.
        val parts = Regex("(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun), ([0-9]{2}) ([A-Z][a-z]{2}) ([0-9]{4}) ([0-9]{2}):([0-9]{2}):([0-9]{2}) GMT").matchEntire(text)?.groupValues ?: return 1000
        return try {
            val month = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec").indexOf(parts[2]) + 1
            val end = LocalDateTime(parts[3].toInt(), month, parts[1].toInt(), parts[4].toInt(), parts[5].toInt(), parts[6].toInt()).toInstant(TimeZone.UTC)
            (end - clock.now()).inWholeMilliseconds.coerceAtLeast(0)
        } catch (_: IllegalArgumentException) { 1000 }
    }
}
