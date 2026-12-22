plugins { base }

val androidOnly = providers.gradleProperty("verificationTargets").orElse("all").get() == "android"
val activeBuilds = if (androidOnly) listOf("shared", "androidApp") else listOf("shared", "androidApp", "webApp")

// Included build tasks remain addressable as :androidApp:assembleDebug, etc.
tasks.named("build") {
    dependsOn(gradle.includedBuild("androidApp").task(":assembleDebug"))
    if (!androidOnly) dependsOn(gradle.includedBuild("webApp").task(":jsBrowserDistribution"))
}
tasks.named("check") {
    dependsOn(gradle.includedBuild("shared").task(":testAndroidHostTest"))
    dependsOn(gradle.includedBuild("androidApp").task(":testDebugUnitTest"))
    if (!androidOnly) dependsOn(gradle.includedBuild("webApp").task(":jsBrowserTest"))
}
tasks.named("clean") {
    activeBuilds.forEach {
        dependsOn(gradle.includedBuild(it).task(":clean"))
    }
}
tasks.register("lockDependencies") {
    activeBuilds.forEach {
        dependsOn(gradle.includedBuild(it).task(":lockDependencies"))
    }
}
