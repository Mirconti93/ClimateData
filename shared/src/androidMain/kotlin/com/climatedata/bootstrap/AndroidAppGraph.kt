package com.climatedata.bootstrap

import io.ktor.client.engine.okhttp.OkHttp
import kotlin.time.Clock

/** Android-only real transport factory; construction performs no network request. */
object AndroidAppGraph {
    fun create(clock: Clock = Clock.System): AppGraph = AppGraph.create(OkHttp.create {
        config { retryOnConnectionFailure(false); followRedirects(false); followSslRedirects(false) }
    }, clock)
}
