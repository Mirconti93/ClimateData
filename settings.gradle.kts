rootProject.name = "ClimateData"

// Aggregator only: each directory owns its settings, plugins, and dependency graph.
includeBuild("shared")
includeBuild("androidApp")
val verificationTargets = providers.gradleProperty("verificationTargets").orElse("all").get()
require(verificationTargets in setOf("all", "android-web", "android")) {
    "Unknown verificationTargets: $verificationTargets"
}
if (verificationTargets != "android") {
    includeBuild("webApp")
}
