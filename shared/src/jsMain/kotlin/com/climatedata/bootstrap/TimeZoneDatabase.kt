@file:OptIn(ExperimentalJsExport::class)

package com.climatedata.bootstrap

/** Register IANA zones with js-joda before application/test consumers use datetime. */
@JsModule("@js-joda/timezone")
@JsNonModule
external object JsJodaTimeZoneModule

// Export keeps the registration reachable in both tests and the production JS bundle.
@JsExport
val jsJodaTimeZones = JsJodaTimeZoneModule
