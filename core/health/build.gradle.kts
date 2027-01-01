plugins {
    id("fit.android.library")
    id("fit.hilt")
}
dependencies {
    api(projects.core.model)
    api(libs.androidx.health.connect)
    implementation(libs.coroutines.android)
}
