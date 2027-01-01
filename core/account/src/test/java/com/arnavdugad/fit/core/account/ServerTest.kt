package com.arnavdugad.fit.core.account

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ServerTest {
    private val calls = mutableListOf<HttpRequestData>()

    private fun server(status: HttpStatusCode = HttpStatusCode.OK, body: String = "") = Server(
        HttpClient(
            MockEngine {
                calls += it
                respond(body, status)
            },
        ),
        "https://server.test",
    ) { "token" }

    @Test
    fun `sends the id with the person's token`() = runTest {
        server(HttpStatusCode.NoContent).saveDevice("abc")
        val call = calls.single()
        assertEquals("PUT https://server.test/v1/device", "${call.method.value} ${call.url}")
        assertEquals("Bearer token", call.headers["Authorization"])
        assertEquals("""{"id":"abc"}""", call.body.toByteArray().decodeToString())
    }

    @Test
    fun `reads the push report and ignores new fields`() = runTest {
        assertEquals(PushReport(1, 0), server(body = """{"sent":1,"removed":0,"later":true}""").sendTestPush())
    }

    @Test
    fun `names each problem`() {
        val expected = mapOf(
            HttpStatusCode.Unauthorized to AccountError.SignInAgain,
            HttpStatusCode.TooManyRequests to AccountError.SlowDown,
            HttpStatusCode.ServiceUnavailable to AccountError.PushNotReady,
            HttpStatusCode.InternalServerError to AccountError.Server,
        )
        for ((status, error) in expected) assertEquals(error, problem { server(status).sendTestPush() })
        assertEquals(AccountError.Server, problem { server(body = "<html>").sendTestPush() })
    }

    @Test
    fun `a lost connection is offline`() {
        val broken = Server(HttpClient(MockEngine { throw IOException("no network") }), "https://server.test") { "token" }
        assertEquals(AccountError.Offline, problem { broken.forgetMe() })
    }

    private fun problem(block: suspend () -> Unit) =
        assertThrows(AccountException::class.java) { runTest { block() } }.error
}
