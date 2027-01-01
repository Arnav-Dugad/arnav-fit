plugins {
    id("fit.android.library")
    id("fit.android.compose")
}
android { defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.activity.compose)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    androidTestImplementation(libs.androidx.emoji2)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
