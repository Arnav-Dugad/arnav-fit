plugins {
    id("fit.android.library")
    id("fit.hilt")
}
dependencies {
    api(projects.core.model)
    implementation(projects.core.database)
    implementation(projects.core.health)
    implementation(libs.androidx.datastore)
    implementation(libs.coroutines.android)
    testImplementation(libs.coroutines.test)
}
