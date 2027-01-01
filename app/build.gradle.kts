plugins {
    id("fit.android.application")
    id("fit.android.compose")
    id("fit.hilt")
    id("fit.serialization")
}

val version = providers.gradleProperty("arnavfit.versionName").get()
val parts = version.split(".").map(String::toInt)
// Kept out of the repo. Without it the app builds and runs, and the sign-in test is not shown.
val hasFirebase = file("google-services.json").exists()
if (hasFirebase) apply(plugin = "com.google.gms.google-services")
// Google sign-in needs the release key and a Google account, so test builds can sign in without a name instead.
val testAnonymous = providers.gradleProperty("arnavfit.testAnonymous").getOrElse("false")
val releasePage = "https://github.com/Arnav-Dugad/arnav-fit/releases"

android {
    namespace = PACKAGE
    defaultConfig {
        applicationId = PACKAGE
        targetSdk = 37
        versionName = version
        versionCode = parts[0] * 10_000 + parts[1] * 100 + parts[2]
        buildConfigField("String", "UPDATE_URL", "\"$releasePage/latest/download/update.json\"")
        buildConfigField("boolean", "TEST_ANONYMOUS", "false")
        if (!hasFirebase) resValue("string", "default_web_client_id", "")
    }
    buildTypes {
        debug {
            ndk.abiFilters += setOf("arm64-v8a", "x86_64") // x86_64 is the emulator.
            buildConfigField("boolean", "TEST_ANONYMOUS", testAnonymous)
            // Lets the update flow be tested against a server on this computer.
            providers.gradleProperty("arnavfit.testUpdateUrl").orNull?.let { buildConfigField("String", "UPDATE_URL", "\"$it\"") }
        }
        release {
            // One APK for phones, so updates stay small. The Play flavour adds Chromebooks.
            //noinspection ChromeOsAbiSupport
            ndk.abiFilters += "arm64-v8a"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("benchmark") {
            initWith(getByName("release"))
            buildConfigField("boolean", "TEST_ANONYMOUS", testAnonymous)
            ndk.abiFilters += "x86_64"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            // A profile has to name the code as we wrote it. See scripts/profile.ps1.
            if (providers.gradleProperty("arnavfit.profile").isPresent) {
                isMinifyEnabled = false
                isShrinkResources = false
            }
        }
    }
    flavorDimensions += "store"
    productFlavors {
        create("github") { dimension = "store" }
        create("play") {
            dimension = "store"
            ndk.abiFilters += "x86_64" // Costs nothing: Play sends each device only its own part.
        }
    }
    buildFeatures.buildConfig = true
    buildFeatures.resValues = true
    androidResources.generateLocaleConfig = false
    dependenciesInfo.includeInApk = false
}
dependencies {
    implementation(projects.core.account)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.health)
    implementation(projects.core.location)
    implementation(projects.core.model)
    implementation(projects.feature.lab)
    implementation(projects.feature.today)
    implementation(projects.feature.you)
    "githubImplementation"(projects.feature.update)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.haze)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.splashscreen)
    implementation(libs.serialization.json)
}
