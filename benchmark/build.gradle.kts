plugins { id("fit.android.test") }

android {
    namespace = "$PACKAGE.benchmark"
    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    flavorDimensions += "store"
    productFlavors { create("github") { dimension = "store" } }
}
androidComponents { beforeVariants { it.enable = it.buildType == "benchmark" } }

dependencies {
    implementation(libs.androidx.benchmark.macro)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.junit)
}
