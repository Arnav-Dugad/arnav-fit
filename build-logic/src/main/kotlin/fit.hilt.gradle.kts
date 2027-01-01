plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

dependencies {
    "implementation"(lib("hilt-android"))
    "ksp"(lib("hilt-compiler"))
}

// Hilt 2.61 brings a metadata reader that stops at Kotlin 2.4. Remove once Hilt supports 2.5 itself.
configurations.configureEach { resolutionStrategy.force(lib("kotlin-metadata")) }
