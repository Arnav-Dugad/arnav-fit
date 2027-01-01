plugins { id("com.android.application") }

/** Signing details live outside the repo: environment in CI, ~/.gradle/gradle.properties at home. */
fun signing(name: String) = providers.environmentVariable("ARNAVFIT_$name").orElse(providers.gradleProperty("ARNAVFIT_$name")).orNull

android {
    sharedAndroid()
    signingConfigs {
        signing("KEYSTORE")?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = signing("STORE_PASSWORD")
                keyAlias = signing("KEY_ALIAS")
                keyPassword = signing("KEY_PASSWORD")
            }
        }
    }
    // Without a key the release stays unsigned. It never falls back to the debug key.
    buildTypes.named("release") { signingConfig = signingConfigs.findByName("release") }
}
kotlin { compilerOptions { allWarningsAsErrors = true } }
dependencies { "testImplementation"(lib("junit")) }
