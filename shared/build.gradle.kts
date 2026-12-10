import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.library)
}
kotlin {
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    iosArm64 { binaries.framework { baseName = "ClimateShared"; isStatic = true } }
    iosSimulatorArm64 { binaries.framework { baseName = "ClimateShared"; isStatic = true } }
    js(IR) { browser(); compilerOptions { target.set("es2015") } }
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
        commonTest.dependencies { implementation(kotlin("test")); implementation(libs.ktor.mock) }
        androidMain.dependencies { implementation(libs.ktor.okhttp) }
        iosMain.dependencies { implementation(libs.ktor.darwin) }
        jsMain.dependencies { implementation(libs.ktor.js) }
    }
}
android {
    namespace = "com.climatedata.shared"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
