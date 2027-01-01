// Plugins come from build-logic, so every module shares one configuration.
val detekt by configurations.creating
dependencies { detekt(libs.detekt.cli) }

tasks.register<JavaExec>("detekt") {
    group = "verification"
    description = "Static analysis of all Kotlin sources."
    classpath = detekt
    mainClass = "io.gitlab.arturbosch.detekt.cli.Main"
    args(
        "--input", "app/src,gallery/src,benchmark/src,core,feature",
        "--excludes", "**/build/**",
        "--config", "config/detekt/detekt.yml",
        "--build-upon-default-config",
        "--parallel",
    )
}
