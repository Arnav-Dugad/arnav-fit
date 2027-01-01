package com.arnavdugad.fit.feature.update

import androidx.annotation.StringRes

sealed interface UpdateState {
    /** The version on offer, if there is one. */
    val offer: UpdateManifest? get() = null

    data object Idle : UpdateState

    data object Checking : UpdateState

    data object Current : UpdateState

    data class Available(override val offer: UpdateManifest) : UpdateState

    data class Downloading(override val offer: UpdateManifest, val bytes: Long) : UpdateState {
        val progress: Float get() = (bytes.toFloat() / offer.apk.sizeBytes).coerceIn(0f, 1f)
    }

    /** [installsItself] means Android will wake us to install it once nobody is using the app. */
    data class Ready(override val offer: UpdateManifest, val installsItself: Boolean = false) : UpdateState

    /** The user must allow this app to install updates. */
    data class NeedsPermission(override val offer: UpdateManifest) : UpdateState

    data class Installing(override val offer: UpdateManifest) : UpdateState

    data class Failed(override val offer: UpdateManifest?, val reason: UpdateError) : UpdateState
}

enum class UpdateError(@param:StringRes val message: Int) {
    Offline(R.string.update_error_offline),
    NoRelease(R.string.update_error_no_release),
    Manifest(R.string.update_error_manifest),
    Hash(R.string.update_error_hash),
    Signature(R.string.update_error_signature),
    Storage(R.string.update_error_storage),
    Cancelled(R.string.update_error_cancelled),
    Blocked(R.string.update_error_blocked),
    Install(R.string.update_error_install),
}

enum class UpdateMode { Automatic, Ask, Manual }

internal class UpdateException(val reason: UpdateError, cause: Throwable? = null) : Exception(reason.name, cause)
