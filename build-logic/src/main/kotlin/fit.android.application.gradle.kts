plugins { id("com.android.application") }

android { sharedAndroid() }
kotlin { compilerOptions { allWarningsAsErrors = true } }
dependencies { "testImplementation"(lib("junit")) }
