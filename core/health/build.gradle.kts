plugins {
    id("fit.android.library")
    id("fit.hilt")
}
android { defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
dependencies {
    api(projects.core.model)
    api(libs.androidx.health.connect)
    implementation(libs.coroutines.android)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
