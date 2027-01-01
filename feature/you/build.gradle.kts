plugins {
    id("fit.android.library")
    id("fit.android.compose")
    id("fit.hilt")
}
dependencies {
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.model)
    implementation(libs.androidx.health.connect)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
}
