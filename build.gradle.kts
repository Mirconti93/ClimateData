plugins { base }

// Included build tasks remain addressable as :androidApp:assembleDebug, etc.
tasks.named("build") {
    dependsOn(gradle.includedBuild("androidApp").task(":assembleDebug"))
    dependsOn(gradle.includedBuild("webApp").task(":jsBrowserDistribution"))
}
tasks.named("check") {
    dependsOn(gradle.includedBuild("shared").task(":testAndroidHostTest"))
    dependsOn(gradle.includedBuild("androidApp").task(":testDebugUnitTest"))
    dependsOn(gradle.includedBuild("webApp").task(":jsBrowserTest"))
}
tasks.named("clean") {
    listOf("shared", "androidApp", "webApp").forEach {
        dependsOn(gradle.includedBuild(it).task(":clean"))
    }
}
tasks.register("lockDependencies") {
    listOf("shared", "androidApp", "webApp").forEach {
        dependsOn(gradle.includedBuild(it).task(":lockDependencies"))
    }
}
