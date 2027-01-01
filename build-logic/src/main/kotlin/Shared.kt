import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

const val PACKAGE = "com.arnavdugad.fit"

val Project.catalog: VersionCatalog get() = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun Project.lib(alias: String) = catalog.findLibrary(alias).get()

fun CommonExtension.sharedAndroid() {
    // Haze 2.3 needs 37.1 to compile, and MapLibre Compose needs 37.2.
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig.minSdk = 36
    compileOptions.sourceCompatibility = JavaVersion.VERSION_17
    compileOptions.targetCompatibility = JavaVersion.VERSION_17
    lint.warningsAsErrors = true
    lint.abortOnError = true
    lint.checkReleaseBuilds = false
    // Version bumps are reviewed by hand, so a new upstream release must not break CI.
    lint.disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
}

/** Holds nothing. Only one task at a time may use it. */
abstract class HiltTurns : org.gradle.api.services.BuildService<org.gradle.api.services.BuildServiceParameters.None>
