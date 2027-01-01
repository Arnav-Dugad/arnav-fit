plugins { id("org.jetbrains.kotlin.plugin.compose") }

dependencies {
    "implementation"(platform(lib("compose-bom")))
    "implementation"(lib("compose-foundation"))
    "implementation"(lib("compose-material3"))
    "implementation"(lib("compose-ui"))
    "implementation"(lib("compose-ui-tooling-preview"))
    "debugImplementation"(lib("compose-ui-tooling"))
}
