rootProject.name = "ClimateData"

// Aggregator only: each directory owns its settings, plugins, and dependency graph.
includeBuild("shared")
includeBuild("androidApp")
includeBuild("webApp")
