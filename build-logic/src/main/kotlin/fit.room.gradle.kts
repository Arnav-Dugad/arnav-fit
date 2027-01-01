plugins {
    id("com.google.devtools.ksp")
    id("androidx.room3")
}

room3 { schemaDirectory("$projectDir/schemas") }
dependencies {
    "api"(lib("androidx-room-runtime"))
    "ksp"(lib("androidx-room-compiler"))
}
