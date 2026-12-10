plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.application) apply false
}

// Lock actual resolved graphs, not just the direct version catalog entries.
allprojects {
    dependencyLocking { lockAllConfigurations() }
    tasks.register("lockDependencies") {
        notCompatibleWithConfigurationCache("Resolves configurations explicitly to generate locks")
        doLast {
            configurations.filter { it.isCanBeResolved && (it.name.endsWith("CompileClasspath") || it.name.endsWith("RuntimeClasspath") || it.name == "jsCompileClasspath") }
                .forEach { configuration ->
                    // Locks need the dependency graph, not Android artifact transforms.
                    configuration.incoming.resolutionResult.allDependencies.forEach { dependency ->
                        if (dependency is org.gradle.api.artifacts.result.UnresolvedDependencyResult) {
                            throw dependency.failure
                        }
                    }
                }
        }
    }
}
allprojects {
    plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin> {
        extensions.configure<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec> {
            version.set("22.14.0")
        }
    }
}

// Verification callers must also set --project-cache-dir outside the checkout.
val outputRoot = providers.gradleProperty("verificationOutputRoot").orNull?.let(::file)
if (outputRoot != null) {
    require(!outputRoot.canonicalFile.toPath().startsWith(rootDir.canonicalFile.toPath())) {
        "verificationOutputRoot must be outside the repository"
    }
    allprojects {
        layout.buildDirectory.set(outputRoot.resolve(if (path == ":") "root" else path.drop(1).replace(':', '/')))
    }
}
