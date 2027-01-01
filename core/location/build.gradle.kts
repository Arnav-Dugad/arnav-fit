plugins {
    id("fit.android.library")
    id("fit.hilt")
}
dependencies {
    api(projects.core.model)
    implementation(projects.core.database)
    implementation(libs.androidx.core)
    implementation(libs.play.location)
    implementation(libs.coroutines.play)
}
