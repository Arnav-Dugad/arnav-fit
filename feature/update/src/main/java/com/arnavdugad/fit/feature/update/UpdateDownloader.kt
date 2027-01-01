package com.arnavdugad.fit.feature.update

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/** Network and hashing only, with no Android types, so all of it is unit tested. */
internal class UpdateDownloader(
    private val http: HttpClient,
    private val allowPlainHttp: Boolean,
    private val freeBytes: (File) -> Long,
) {

    suspend fun manifest(url: String): UpdateManifest {
        val response = online { http.get(url) { header(HttpHeaders.CacheControl, "no-cache") } }
        if (response.status == HttpStatusCode.NotFound) throw UpdateException(UpdateError.NoRelease)
        if (!response.status.isSuccess()) throw UpdateException(UpdateError.Offline)
        return parseManifest(online { response.bodyAsText() }, allowPlainHttp) ?: throw UpdateException(UpdateError.Manifest)
    }

    /**
     * Downloads into [folder], carrying on from a partial file when there is one. Returns a file
     * only if its size and hash are exactly right; anything else is deleted.
     */
    suspend fun apk(offer: UpdateManifest, folder: File, onBytes: (Long) -> Unit): File {
        val done = File(folder, "${offer.versionCode}.apk")
        if (done.exists() && done.sha256() == offer.apk.sha256) return done
        done.delete()
        folder.mkdirs()
        val part = File(folder, "${offer.apk.sha256}.part")
        folder.listFiles()?.filter { it != part }?.forEach(File::delete)
        if (freeBytes(folder) < (offer.apk.sizeBytes - part.length()) * 2) throw UpdateException(UpdateError.Storage)
        if (part.length() != offer.apk.sizeBytes) fetch(offer, part, onBytes)
        if (part.length() != offer.apk.sizeBytes || part.sha256() != offer.apk.sha256) {
            part.delete()
            throw UpdateException(UpdateError.Hash)
        }
        if (!part.renameTo(done)) throw UpdateException(UpdateError.Storage)
        return done
    }

    private suspend fun fetch(offer: UpdateManifest, part: File, onBytes: (Long) -> Unit) = online {
        val have = part.length().takeIf { it in 1 until offer.apk.sizeBytes } ?: 0L
        http.prepareGet(offer.apk.url) {
            if (have > 0) header(HttpHeaders.Range, "bytes=$have-")
        }.execute { response ->
            if (!response.status.isSuccess()) throw UpdateException(UpdateError.Offline)
            // A server that ignores the range sends the whole file, so start again.
            val resumed = have > 0 && response.status == HttpStatusCode.PartialContent
            response.saveTo(part, append = resumed, limit = offer.apk.sizeBytes, onBytes)
        }
    }

    private suspend fun HttpResponse.saveTo(part: File, append: Boolean, limit: Long, onBytes: (Long) -> Unit) {
        val channel = bodyAsChannel()
        val buffer = ByteArray(BUFFER)
        var total = if (append) part.length() else 0L
        FileOutputStream(part, append).use { out ->
            while (true) {
                val read = channel.readAvailable(buffer)
                if (read < 0) break
                total += read
                if (total > limit) throw UpdateException(UpdateError.Hash)
                out.write(buffer, 0, read)
                onBytes(total)
            }
        }
    }

    private suspend fun <T> online(block: suspend () -> T): T = try {
        block()
    } catch (e: IOException) {
        throw UpdateException(UpdateError.Offline, e)
    }

    private companion object {
        const val BUFFER = 64 * 1024
    }
}

internal fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
