plugins { `kotlin-dsl` }

dependencies {
    implementation(libs.gradle.android)
    implementation(libs.gradle.kotlin)
    implementation(libs.gradle.compose)
    implementation(libs.gradle.ksp)
    implementation(libs.gradle.hilt)
    implementation(libs.gradle.serialization)
    implementation(libs.gradle.room)
    implementation(libs.gradle.google.services)
}
