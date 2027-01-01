package com.arnavdugad.fit.feature.update

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class UpdateDownloaderTest {
    @get:Rule val temp = TemporaryFolder()

    private val content = ByteArray(200_000) { (it % 251).toByte() }
    private val hash = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
    private val offer = UpdateManifest(
        1, 7, "0.0.7", 36, "2027-01-01T00:00:00Z", listOf("One"),
        UpdateManifest.Apk("https://github.com/a/b/releases/download/v0.0.7/app.apk", content.size.toLong(), hash),
    )
    private val asked = mutableListOf<HttpRequestData>()

    private var free = Long.MAX_VALUE

    private fun downloader(answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        UpdateDownloader(HttpClient(MockEngine { asked += it; answer(it) }), allowPlainHttp = false) { free }

    private suspend fun failure(block: suspend () -> Unit): UpdateError {
        try {
            block()
        } catch (e: UpdateException) {
            return e.reason
        }
        fail("Expected the update to stop")
        error("unreachable")
    }

    @Test
    fun `a whole download is verified and kept`() = runTest {
        var last = 0L
        val file = downloader { respond(content) }.apk(offer, temp.root) { last = it }
        assertArrayEquals(content, file.readBytes())
        assertEquals(content.size.toLong(), last)
    }

    @Test
    fun `an interrupted download carries on where it stopped`() = runTest {
        File(temp.root, "$hash.part").writeBytes(content.copyOf(50_000))
        val file = downloader {
            assertEquals("bytes=50000-", it.headers[HttpHeaders.Range])
            respond(content.copyOfRange(50_000, content.size), HttpStatusCode.PartialContent)
        }.apk(offer, temp.root) {}
        assertArrayEquals(content, file.readBytes())
    }

    @Test
    fun `a server that ignores the range does not corrupt the file`() = runTest {
        File(temp.root, "$hash.part").writeBytes(content.copyOf(50_000))
        assertArrayEquals(content, downloader { respond(content) }.apk(offer, temp.root) {}.readBytes())
    }

    @Test
    fun `a changed file is deleted`() = runTest {
        val changed = content.copyOf().also { it[1000] = 99 }
        assertEquals(UpdateError.Hash, failure { downloader { respond(changed) }.apk(offer, temp.root) {} })
        assertEquals(emptyList<File>(), temp.root.listFiles()!!.toList())
    }

    @Test
    fun `a file larger than promised stops early`() = runTest {
        assertEquals(UpdateError.Hash, failure { downloader { respond(content + content) }.apk(offer, temp.root) {} })
    }

    @Test
    fun `a verified file is not downloaded twice, and old ones are cleared`() = runTest {
        File(temp.root, "6.apk").writeText("old")
        val downloader = downloader { respond(content) }
        downloader.apk(offer, temp.root) {}
        downloader.apk(offer, temp.root) {}
        assertEquals(1, asked.size)
        assertFalse(File(temp.root, "6.apk").exists())
    }

    @Test
    fun `a full phone is told before anything downloads`() = runTest {
        free = content.size.toLong()
        assertEquals(UpdateError.Storage, failure { downloader { respond(content) }.apk(offer, temp.root) {} })
        assertEquals(0, asked.size)
    }

    @Test
    fun `a dropped connection keeps the part that arrived`() = runTest {
        File(temp.root, "$hash.part").writeBytes(content.copyOf(50_000))
        assertEquals(UpdateError.Offline, failure { downloader { throw IOException("gone") }.apk(offer, temp.root) {} })
        assertEquals(50_000L, File(temp.root, "$hash.part").length())
    }

    @Test
    fun `no release yet and no network are different answers`() = runTest {
        val url = "https://github.com/a/b/releases/latest/download/update.json"
        assertEquals(UpdateError.NoRelease, failure { downloader { respond("", HttpStatusCode.NotFound) }.manifest(url) })
        assertEquals(UpdateError.Offline, failure { downloader { throw IOException("gone") }.manifest(url) })
        assertEquals(UpdateError.Manifest, failure { downloader { respond("<html>") }.manifest(url) })
        assertEquals(offer, downloader { respond(offer.toJson()) }.manifest(url))
    }

    @Test
    fun `only complete manifests from github over https are trusted`() {
        fun parsed(change: UpdateManifest.() -> UpdateManifest, http: Boolean = false) = parseManifest(offer.change().toJson(), http)
        assertNotNull(parsed({ this }))
        assertNull(parsed({ copy(schema = 2) }))
        assertNull(parsed({ copy(versionName = "1.0 <b>") }))
        assertNull(parsed({ copy(apk = apk.copy(sha256 = "abc")) }))
        assertNull(parsed({ copy(apk = apk.copy(sizeBytes = 0)) }))
        assertNull(parsed({ copy(apk = apk.copy(url = "https://github.com.evil.example/app.apk")) }))
        assertNull(parsed({ copy(apk = apk.copy(url = "http://github.com/app.apk")) }))
        assertNotNull(parsed({ copy(apk = apk.copy(url = "http://10.0.2.2:8099/app.apk")) }, http = true))
        assertNull(parseManifest("{}", false))
    }

    @Test
    fun `fields added by later versions are ignored`() =
        assertTrue(parseManifest(offer.toJson().dropLast(1) + ""","later":true}""", false) == offer)
}
