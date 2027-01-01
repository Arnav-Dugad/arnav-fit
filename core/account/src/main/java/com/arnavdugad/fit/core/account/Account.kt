package com.arnavdugad.fit.core.account

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AccountConfig(
    val serverUrl: String,
    /** The web client id: Google issues the token for our server, not for the phone. */
    val webClientId: String,
    /** Test builds only. Google sign-in needs the release key and a Google account on the device. */
    val anonymous: Boolean,
)

data class Person(val name: String?, val email: String?)

/** Sign-in and this phone's address for push messages. */
@Singleton
class Account @Inject constructor(@ApplicationContext private val context: Context, private val config: AccountConfig) {
    /** False in builds made without the Firebase file. Nothing else here may be used then. */
    val isAvailable: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val credentials by lazy { CredentialManager.create(context) }
    private val server by lazy { Server(httpClient(), config.serverUrl, ::idToken) }
    private val one = Mutex()
    private var savedDevice: String? = null

    private val mutablePerson = MutableStateFlow(if (isAvailable) auth.currentUser?.asPerson() else null)
    val person: StateFlow<Person?> = mutablePerson.asStateFlow()

    private val mutableLastPush = MutableStateFlow<Long?>(null)

    /** When the newest message arrived while the app was open, on the [SystemClock.elapsedRealtime] clock. */
    val lastPush: StateFlow<Long?> = mutableLastPush.asStateFlow()

    /** Returns false if the person closed Google's sheet. */
    suspend fun signIn(activity: Activity): Boolean = firebase {
        if (config.anonymous) {
            auth.signInAnonymously().await()
        } else {
            auth.signInWithCredential(askGoogle(activity) ?: return@firebase false).await()
        }
        mutablePerson.value = auth.currentUser?.asPerson()
        true
    }

    /** Safe to repeat: registers this phone with Google and tells our server. */
    suspend fun connectPhone() = one.withLock {
        firebase {
            createPushChannel(context)
            setAutoInit(true)
            FirebaseMessaging.getInstance().register().await()
            saveDevice(FirebaseInstallations.getInstance().id.await())
        }
    }

    suspend fun sendTestPush(): PushReport = firebase { server.sendTestPush() }

    suspend fun signOut() = one.withLock { forgetPhone() }

    /** Deletes the account and everything our server holds about it. */
    suspend fun delete() = one.withLock {
        firebase {
            server.forgetMe()
            savedDevice = null
            auth.currentUser?.delete()?.await()
        }
        forgetPhone()
    }

    /** Google gave this phone a new id, or is confirming the one it has. */
    internal suspend fun onRegistered(id: String) = one.withLock {
        if (isAvailable && auth.currentUser != null) firebase { saveDevice(id) }
    }

    internal fun onPush() {
        mutableLastPush.value = SystemClock.elapsedRealtime()
    }

    /** Looks like a plain setter, but it waits for Google and crashes the app on the main thread. */
    private suspend fun setAutoInit(on: Boolean) = withContext(Dispatchers.IO) { FirebaseMessaging.getInstance().isAutoInitEnabled = on }

    private suspend fun saveDevice(id: String) {
        if (savedDevice == id) return
        server.saveDevice(id)
        savedDevice = id
    }

    private suspend fun forgetPhone() {
        savedDevice = null
        setAutoInit(false)
        auth.signOut()
        mutablePerson.value = null
        try {
            FirebaseMessaging.getInstance().unregister().await()
        } catch (_: FirebaseException) {
            // Offline. Our server drops the phone when it is next refused.
        } catch (_: IOException) {
            // The same, reported differently.
        }
        try {
            credentials.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // Only affects which account Google offers next time.
        }
    }

    private suspend fun askGoogle(activity: Activity): AuthCredential? {
        val option = GetSignInWithGoogleOption.Builder(config.webClientId).build()
        return try {
            val answer = credentials.getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
            GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(answer.credential.data).idToken, null)
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (e: GetCredentialException) {
            throw AccountException(AccountError.NoGoogle, e)
        } catch (e: GoogleIdTokenParsingException) {
            throw AccountException(AccountError.NoGoogle, e)
        }
    }

    private suspend fun idToken(): String =
        auth.currentUser?.getIdToken(false)?.await()?.token ?: throw AccountException(AccountError.SignInAgain)

    private suspend fun <T> firebase(block: suspend () -> T): T = try {
        block()
    } catch (e: FirebaseNetworkException) {
        throw AccountException(AccountError.Offline, e)
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        throw AccountException(AccountError.SignInAgain, e)
    } catch (e: FirebaseAuthInvalidUserException) {
        throw AccountException(AccountError.SignInAgain, e)
    } catch (e: FirebaseException) {
        throw AccountException(AccountError.Server, e)
    } catch (e: IOException) {
        // Play services reports a missing connection this way.
        throw AccountException(AccountError.Offline, e)
    }

    /** After a restart Firebase returns empty text where there was nothing. */
    private fun FirebaseUser.asPerson() = Person(displayName?.ifBlank { null }, email?.ifBlank { null })
}

private const val TIMEOUT_MS = 15_000L

private fun httpClient() = HttpClient(OkHttp) {
    install(HttpTimeout) {
        requestTimeoutMillis = TIMEOUT_MS
        connectTimeoutMillis = TIMEOUT_MS
    }
}
