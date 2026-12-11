// Shared build policy; each application/library remains an independent Gradle build.
dependencyLocking {
    lockAllConfigurations()
    ignoredDependencies.add("org.jetbrains.kotlin:kotlin-stdlib-common")
}
tasks.register("lockDependencies") {
    notCompatibleWithConfigurationCache("Resolves configurations explicitly to generate locks")
    doLast {
        configurations.filter { it.isCanBeResolved && (it.name.endsWith("CompileClasspath") || it.name.endsWith("RuntimeClasspath") || it.name == "jsCompileClasspath") }
            .forEach { configuration ->
                configuration.incoming.resolutionResult.allDependencies.forEach { dependency ->
                    if (dependency is org.gradle.api.artifacts.result.UnresolvedDependencyResult) throw dependency.failure
                }
            }
    }
}
tasks.register("verifyToolchain") {
    notCompatibleWithConfigurationCache("Inspects resolved plugin classes and runtime versions")
    doLast {
        check(gradle.gradleVersion == "9.5.1") { "Expected Gradle 9.5.1, got ${gradle.gradleVersion}" }
        check(JavaVersion.current() == JavaVersion.VERSION_17) { "Expected runtime JDK 17, got ${JavaVersion.current()}" }
        val kotlinPlugin = plugins.findPlugin("org.jetbrains.kotlin.multiplatform")
            ?: plugins.getPlugin("org.jetbrains.kotlin.plugin.compose")
        val kotlinOrigin = kotlinPlugin.javaClass.protectionDomain.codeSource.location.toString()
        check(kotlinOrigin.contains("2.4.21")) { "Unexpected resolved Kotlin plugin: $kotlinOrigin" }
        val androidPlugin = plugins.findPlugin("com.android.application")
            ?: plugins.findPlugin("com.android.kotlin.multiplatform.library")
        if (androidPlugin != null) {
            val versionClass = androidPlugin.javaClass.classLoader.loadClass("com.android.Version")
            val agp = versionClass.getField("ANDROID_GRADLE_PLUGIN_VERSION").get(null)
            check(agp == "9.1.0") { "Expected AGP 9.1.0, got $agp" }
            println("TOOLCHAIN agp=$agp")
        }
        println("TOOLCHAIN gradle=${gradle.gradleVersion} java=17 kotlin=2.4.21")
    }
}
val outputRoot = providers.gradleProperty("verificationOutputRoot").orNull?.let(::file)
if (outputRoot != null) {
    require(!outputRoot.canonicalFile.toPath().startsWith(rootDir.parentFile.canonicalFile.toPath())) {
        "verificationOutputRoot must be outside the repository"
    }
    layout.buildDirectory.set(outputRoot.resolve(rootProject.name))
}
