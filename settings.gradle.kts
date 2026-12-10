pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    // Kotlin's Node setup registers its official distribution repository.
    repositories { google(); mavenCentral() }
}
rootProject.name = "ClimateData"
include(":shared", ":androidApp", ":webApp")
