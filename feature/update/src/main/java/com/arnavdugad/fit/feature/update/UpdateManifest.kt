package com.arnavdugad.fit.feature.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.net.URI

/**
 * The `update.json` attached to every GitHub Release. Reading it from the release download address
 * instead of the GitHub API avoids the API's limit of 60 requests an hour per network address.
 */
@Serializable
data class UpdateManifest(
    val schema: Int,
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val publishedAt: String,
    val notes: List<String> = emptyList(),
    val apk: Apk,
) {
    @Serializable
    data class Apk(val url: String, val sizeBytes: Long, val sha256: String)
}

private const val SCHEMA = 1
private const val MAX_APK_BYTES = 300L * 1024 * 1024
private val Sha256 = Regex("[0-9a-f]{64}")
private val VersionName = Regex("[0-9A-Za-z.+-]{1,32}")
private val format = Json { ignoreUnknownKeys = true }

/** Null when the text is not a manifest this version understands. It is never partly trusted. */
internal fun parseManifest(text: String, allowPlainHttp: Boolean): UpdateManifest? {
    val manifest = try {
        format.decodeFromString<UpdateManifest>(text)
    } catch (_: SerializationException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    val valid = manifest.schema == SCHEMA &&
        manifest.versionCode > 0 &&
        VersionName.matches(manifest.versionName) &&
        manifest.apk.sizeBytes in 1..MAX_APK_BYTES &&
        Sha256.matches(manifest.apk.sha256) &&
        isAllowed(manifest.apk.url, allowPlainHttp)
    return manifest.takeIf { valid }
}

private fun isAllowed(url: String, allowPlainHttp: Boolean): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.host != null && (uri.scheme == "https" && uri.host == "github.com" || allowPlainHttp && uri.scheme == "http")
}

internal fun UpdateManifest.toJson(): String = format.encodeToString(UpdateManifest.serializer(), this)
