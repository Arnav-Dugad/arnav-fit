pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "arnav-fit"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app", ":gallery", ":benchmark")
include(":core:account", ":core:data", ":core:model", ":core:designsystem", ":core:database", ":core:health", ":core:location", ":core:map")
include(":feature:lab", ":feature:today", ":feature:update", ":feature:you")
