package com.arnavdugad.fit.feature.update

/** Supplied by the app. Tests and the debug build point [manifestUrl] somewhere local. */
data class UpdateConfig(
    val manifestUrl: String,
    val versionCode: Long,
    val versionName: String,
    /** True only in debug builds, so the whole flow can be tested against this computer. */
    val allowPlainHttp: Boolean,
)

/** Lets the app hold an install back, for example while a run is being recorded. */
fun interface InstallGate {
    fun isBusy(): Boolean
}
