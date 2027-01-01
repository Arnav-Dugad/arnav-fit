plugins {
    id("fit.android.application")
    id("fit.android.compose")
}

// Shows the design system by itself, with made-up data. It is never part of the real app.
android {
    namespace = "$PACKAGE.gallery"
    defaultConfig {
        applicationId = "$PACKAGE.gallery"
        targetSdk = 37
        versionName = providers.gradleProperty("arnavfit.look").get()
        versionCode = versionName!!.toInt()
    }
    buildTypes {
        debug { ndk.abiFilters += setOf("arm64-v8a", "x86_64") }
        release {
            //noinspection ChromeOsAbiSupport
            ndk.abiFilters += "arm64-v8a"
            // To try the shrunk build on the emulator: -Parnavfit.emulator=true
            if (providers.gradleProperty("arnavfit.emulator").isPresent) ndk.abiFilters += "x86_64"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    androidResources.generateLocaleConfig = false
    dependenciesInfo.includeInApk = false
}
dependencies {
    implementation(projects.core.designsystem)
    implementation(projects.core.map)
    implementation(projects.core.model)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.haze)
}
