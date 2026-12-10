plugins { alias(libs.plugins.kotlin.multiplatform) }
kotlin {
    js(IR) {
        browser()
        compilerOptions { target.set("es2015") }
        binaries.executable()
    }
    sourceSets {
        jsMain.dependencies { implementation(project(":shared")); implementation(libs.dom) }
        jsTest.dependencies { implementation(kotlin("test")) }
    }
}
