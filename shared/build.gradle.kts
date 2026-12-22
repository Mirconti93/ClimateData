import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.library)
}
apply(from = "../gradle/module-conventions.gradle.kts")
group = "com.climatedata"
version = "0.1.0"

plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin> {
    extensions.configure<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec> {
        version.set("22.14.0")
    }
}

kotlin {
    android {
        namespace = "com.climatedata.shared"
        compileSdk = 36
        minSdk = 26
        buildToolsVersion = "36.0.0"
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        withHostTestBuilder {}.configure {}
    }
    // Explicit partial verification profile; production/default builds retain Apple targets.
    val verificationTargets = providers.gradleProperty("verificationTargets").orElse("all").get()
    require(verificationTargets in setOf("all", "android-web", "android")) { "Unknown verificationTargets: $verificationTargets" }
    if (verificationTargets == "all") {
        iosArm64 { binaries.framework { baseName = "ClimateShared"; isStatic = true } }
        iosSimulatorArm64 { binaries.framework { baseName = "ClimateShared"; isStatic = true } }
    }
    if (verificationTargets != "android") {
        js {
            browser { testTask { useKarma { useChromeHeadless() } } }
            compilerOptions { target.set("es2015") }
        }
    }
    jvmToolchain(17)
    sourceSets {
        commonMain.dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.serialization.json)
            implementation(libs.datetime)
            implementation(libs.ktor.core)
            implementation(libs.ktor.content.negotiation)
            implementation(libs.ktor.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.ktor.mock)
            implementation(libs.coroutines.test)
        }
        androidMain.dependencies { implementation(libs.ktor.okhttp) }
        findByName("iosMain")?.dependencies { implementation(libs.ktor.darwin) }
        findByName("jsMain")?.dependencies {
            implementation(libs.ktor.js)
            // Required by kotlinx-datetime 0.7.1 for IANA time zones in Kotlin/JS.
            implementation(npm("@js-joda/timezone", "2.3.0"))
        }
    }
}
