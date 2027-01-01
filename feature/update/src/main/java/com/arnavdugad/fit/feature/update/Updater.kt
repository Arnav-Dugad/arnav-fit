package com.arnavdugad.fit.feature.update

import android.content.Context
import android.content.pm.PackageInstaller
import android.os.storage.StorageManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** The whole update flow: find, download, verify, install. One job at a time. */
@Singleton
class Updater @Inject constructor(
    @ApplicationContext private val context: Context,
    val config: UpdateConfig,
    private val gate: InstallGate,
) {
    private val store = UpdateStore(context)
    private val installer = ApkInstaller(context)
    private val notices = UpdateNotices(context)
    private val folder = File(context.cacheDir, "updates")
    private val downloader = UpdateDownloader(
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 30_000
            }
        },
        config.allowPlainHttp,
        // Counts space Android can free by clearing other apps' caches.
        freeBytes = { context.getSystemService(StorageManager::class.java).run { getAllocatableBytes(getUuidForPath(it)) } },
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val one = Mutex()
    private var job: Job? = null
    private val current = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val news = MutableStateFlow<UpdateManifest?>(null)

    val state: StateFlow<UpdateState> = current
    val mode: Flow<UpdateMode> = store.mode
    val checkedAt: Flow<Long?> = store.checkedAt

    /** Set once, right after an update, so the app can show what changed. */
    val whatsNew: StateFlow<UpdateManifest?> = news

    val isBusy: Boolean get() = gate.isBusy()

    /** When the app opens: show what changed, then look for something newer. */
    fun onAppOpened() = run {
        showWhatsNew()
        val saved = store.mode.first()
        UpdateWorker.schedule(context, saved)
        if (saved != UpdateMode.Manual && isStale()) find(downloadToo = false)
    }

    fun check() = run { find(downloadToo = false) }

    fun download() = run { current.value.offer?.let { fetch(it) } }

    fun install() = run { current.value.offer?.let { put(it) } }

    /** Back from the system setting. Carry on without a second tap. */
    fun onReturned() {
        val waiting = current.value as? UpdateState.NeedsPermission ?: return
        if (installer.isAllowed) run { put(waiting.offer) }
    }

    fun setMode(mode: UpdateMode) {
        scope.launch {
            store.setMode(mode)
            UpdateWorker.schedule(context, mode)
            // An update that is already waiting must follow the new choice now, not at the next check.
            one.withLock { (current.value as? UpdateState.Ready)?.let { guarded { ready(it.offer) } } }
        }
    }

    fun dismissWhatsNew() {
        news.value = null
        scope.launch { store.clearPending() }
    }

    /** From the background job. Downloads, then installs or says the update is ready. */
    internal suspend fun refreshInBackground() = one.withLock {
        if (store.mode.first() == UpdateMode.Manual) return@withLock
        guarded {
            find(downloadToo = true)
            val ready = current.value as? UpdateState.Ready ?: return@guarded
            if (!ready.installsItself) notices.ready(ready.offer)
        }
    }

    private suspend fun ready(offer: UpdateManifest) {
        val quietly = store.mode.first() == UpdateMode.Automatic && installer.canInstallQuietly && !gate.isBusy()
        if (quietly) {
            store.installing(offer)
            installer.awaitQuietMoment()
        }
        current.value = UpdateState.Ready(offer, installsItself = quietly)
    }

    /** Hours may have passed and the process may be new, so everything is checked again. */
    internal suspend fun onQuietMoment() = one.withLock {
        if (store.mode.first() != UpdateMode.Automatic || gate.isBusy()) return@withLock
        val offer = store.pending()?.takeIf { it.versionCode > config.versionCode } ?: return@withLock
        guarded { put(offer) }
    }

    internal fun onInstallResult(status: Int, message: String?) {
        val offer = current.value.offer
        Log.i(TAG, "Install result $status $message")
        current.value = when (status) {
            PackageInstaller.STATUS_SUCCESS -> UpdateState.Current
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState.Failed(offer, UpdateError.Cancelled)
            PackageInstaller.STATUS_FAILURE_BLOCKED -> UpdateState.Failed(offer, UpdateError.Blocked)
            PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateState.Failed(offer, UpdateError.Storage)
            else -> UpdateState.Failed(offer, UpdateError.Install)
        }
    }

    internal suspend fun onUpdated() {
        folder.deleteRecursively()
        notices.done(config.versionName)
    }

    private fun run(block: suspend () -> Unit) {
        if (job?.isActive == true) return
        job = scope.launch { one.withLock { guarded(block) } }
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: UpdateException) {
            Log.w(TAG, "Update stopped: ${e.reason}", e)
            current.value = UpdateState.Failed(current.value.offer, e.reason)
        } catch (e: IOException) {
            failed(e)
        } catch (e: SecurityException) {
            failed(e)
        } catch (e: IllegalStateException) {
            failed(e)
        }
    }

    private fun failed(e: Exception) {
        Log.w(TAG, "Android refused the install", e)
        current.value = UpdateState.Failed(current.value.offer, UpdateError.Install)
    }

    private suspend fun find(downloadToo: Boolean) {
        current.value = UpdateState.Checking
        val offer = downloader.manifest(config.manifestUrl)
        store.checked(System.currentTimeMillis())
        when {
            offer.versionCode <= config.versionCode || offer.minSdk > android.os.Build.VERSION.SDK_INT ->
                current.value = UpdateState.Current
            downloadToo || File(folder, "${offer.versionCode}.apk").exists() -> fetch(offer)
            else -> current.value = UpdateState.Available(offer)
        }
    }

    private suspend fun fetch(offer: UpdateManifest) {
        current.value = UpdateState.Downloading(offer, 0)
        val apk = downloader.apk(offer, folder) { current.value = UpdateState.Downloading(offer, it) }
        if (!installer.isGenuine(apk, offer)) {
            apk.delete()
            throw UpdateException(UpdateError.Signature)
        }
        ready(offer)
    }

    private suspend fun put(offer: UpdateManifest) {
        if (gate.isBusy()) return
        if (!installer.isAllowed) {
            current.value = UpdateState.NeedsPermission(offer)
            return
        }
        // Checked again here: the file may have been waiting in the cache for days.
        val apk = downloader.apk(offer, folder) { current.value = UpdateState.Downloading(offer, it) }
        if (!installer.isGenuine(apk, offer)) throw UpdateException(UpdateError.Signature)
        store.installing(offer)
        current.value = UpdateState.Installing(offer)
        installer.install(apk)
    }

    private suspend fun showWhatsNew() {
        val pending = store.pending() ?: return
        if (pending.versionCode == config.versionCode) news.value = pending
        notices.clear()
    }

    private suspend fun isStale() = System.currentTimeMillis() - (store.checkedAt.first() ?: 0) > OPEN_CHECK_MS

    private companion object {
        const val TAG = "Updater"
        const val OPEN_CHECK_MS = 60 * 60 * 1000L
    }
}
