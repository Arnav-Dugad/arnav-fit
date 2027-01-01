plugins {
    id("fit.android.library")
    id("fit.hilt")
    id("fit.serialization")
}
dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.androidx.core)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.coroutines.play)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.installations)
    implementation(libs.firebase.messaging)
    implementation(libs.googleid)
    implementation(libs.ktor.okhttp)
    implementation(libs.serialization.json)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.ktor.mock)
}
