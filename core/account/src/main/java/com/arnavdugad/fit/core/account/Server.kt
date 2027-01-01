package com.arnavdugad.fit.core.account

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

enum class AccountError { Offline, Server, SlowDown, PushNotReady, NoGoogle, SignInAgain }

class AccountException(val error: AccountError, cause: Throwable? = null) : Exception(error.name, cause)

/** How many of the person's phones Google accepted the message for. */
@Serializable
data class PushReport(val sent: Int, val removed: Int)

@Serializable
private data class DeviceBody(val id: String)

/** Our Worker. It knows who is calling from [token] alone. */
internal class Server(private val http: HttpClient, private val baseUrl: String, private val token: suspend () -> String) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun saveDevice(id: String) {
        call(HttpMethod.Put, "/v1/device", json.encodeToString(DeviceBody(id)))
    }

    suspend fun sendTestPush(): PushReport = try {
        json.decodeFromString(call(HttpMethod.Post, "/v1/push/test"))
    } catch (e: SerializationException) {
        throw AccountException(AccountError.Server, e)
    }

    suspend fun forgetMe() {
        call(HttpMethod.Delete, "/v1/me")
    }

    private suspend fun call(how: HttpMethod, path: String, body: String? = null): String = try {
        val response = http.request(baseUrl + path) {
            method = how
            bearerAuth(token())
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        if (!response.status.isSuccess()) throw AccountException(response.problem())
        response.bodyAsText()
    } catch (e: IOException) {
        throw AccountException(AccountError.Offline, e)
    }

    private fun HttpResponse.problem() = when (status) {
        HttpStatusCode.TooManyRequests -> AccountError.SlowDown
        HttpStatusCode.ServiceUnavailable -> AccountError.PushNotReady
        HttpStatusCode.Unauthorized -> AccountError.SignInAgain
        else -> AccountError.Server
    }
}
