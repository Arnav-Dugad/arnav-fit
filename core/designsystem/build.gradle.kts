plugins {
    id("fit.android.library")
    id("fit.android.compose")
}
dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.activity.compose)
    implementation(libs.haze)
    implementation(libs.haze.blur)
}
