import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}
apply(from = "../gradle/module-conventions.gradle.kts")

android {
    namespace = "com.climatedata.android"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "com.climatedata.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "com.climatedata.android.bootstrap.AndroidBootstrapInstrumentation"
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { jvmToolchain(17); compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
tasks.register("verifyAndroidKoin") {
    notCompatibleWithConfigurationCache("Inspects resolved runtime dependencies")
    doLast {
        val modules = configurations.getByName("debugRuntimeClasspath").incoming.resolutionResult
            .allComponents.mapNotNull { it.moduleVersion }
        val koin = modules.filter { it.group == "io.insert-koin" }
        check(koin.any { it.name == "koin-android" } && koin.all { it.version == "4.1.1" })
        check(modules.any { it.group == "androidx.lifecycle" && it.name.startsWith("lifecycle-runtime-compose") && it.version == "2.9.4" })
        println("ANDROID DI koin=4.1.1 lifecycle-runtime-compose=2.9.4")
    }
}
dependencies {
    implementation("com.climatedata:shared:0.1.0")
    implementation(libs.datetime)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.koin.android)
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.koin.test.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.ktor.mock)
    androidTestImplementation(libs.ktor.mock)
}
