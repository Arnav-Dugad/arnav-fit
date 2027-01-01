plugins {
    id("fit.android.library")
    id("fit.android.compose")
    id("fit.hilt")
}
dependencies {
    implementation(projects.core.account)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.health)
    implementation(projects.core.location)
    implementation(projects.core.map)
    implementation(projects.core.model)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.haze)
    implementation(libs.haze.blur)
}
