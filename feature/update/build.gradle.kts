plugins {
    id("fit.android.library")
    id("fit.android.compose")
    id("fit.hilt")
    id("fit.serialization")
}
dependencies {
    implementation(projects.core.designsystem)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work)
    implementation(libs.ktor.okhttp)
    implementation(libs.serialization.json)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.ktor.mock)
}
