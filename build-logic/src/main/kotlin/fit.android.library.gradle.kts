plugins { id("com.android.library") }

android {
    sharedAndroid()
    namespace = PACKAGE + path.replace(":", ".")
}
kotlin { compilerOptions { allWarningsAsErrors = true } }
dependencies { "testImplementation"(lib("junit")) }
