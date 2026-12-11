plugins { alias(libs.plugins.kotlin.multiplatform) }
apply(from = "../gradle/module-conventions.gradle.kts")

plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin> {
    extensions.configure<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec> {
        version.set("22.14.0")
    }
}

kotlin {
    js {
        browser { testTask { useKarma { useChromeHeadless() } } }
        compilerOptions { target.set("es2015") }
        binaries.executable()
    }
    sourceSets {
        jsMain.dependencies { implementation("com.climatedata:shared:0.1.0"); implementation(libs.dom) }
        jsTest.dependencies { implementation(kotlin("test")) }
    }
}
