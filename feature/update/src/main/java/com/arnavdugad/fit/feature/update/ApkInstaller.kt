package com.arnavdugad.fit.feature.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PackageInfoFlags
import android.content.pm.Signature
import java.io.File
import java.io.IOException

internal class ApkInstaller(private val context: Context) {
    private val packages = context.packageManager

    val isAllowed: Boolean get() = packages.canRequestPackageInstalls()

    /** Android only lets an app wait for a quiet moment to update itself once it installed itself. */
    val canInstallQuietly: Boolean
        get() = isAllowed && packages.getInstallSourceInfo(context.packageName).installingPackageName == context.packageName

    /**
     * The hash proves the download is intact. This proves who made it: same app, newer, and signed
     * with the key that signed the running version. Android checks the key again when installing.
     */
    fun isGenuine(apk: File, offer: UpdateManifest): Boolean {
        val flags = PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val candidate = packages.getPackageArchiveInfo(apk.path, flags) ?: return false
        val own = packages.getPackageInfo(context.packageName, flags)
        val ownKeys = own.signingInfo?.apkContentsSigners.orEmpty().toSet<Signature>()
        val candidateKeys = candidate.signingInfo?.apkContentsSigners.orEmpty().toSet<Signature>()
        return candidate.packageName == context.packageName &&
            candidate.longVersionCode == offer.versionCode &&
            candidate.longVersionCode > own.longVersionCode &&
            ownKeys.isNotEmpty() &&
            ownKeys == candidateKeys
    }

    /**
     * Asks Android to wake [QuietMomentReceiver] when the app is not in use. The simpler
     * `commitSessionAfterInstallConstraintsAreMet` waits inside our own process, so it forgets the
     * update when Android clears the app from memory.
     */
    fun awaitQuietMoment() {
        packages.packageInstaller.waitForInstallConstraints(
            listOf(context.packageName),
            PackageInstaller.InstallConstraints.GENTLE_UPDATE,
            report(QUIET, QuietMomentReceiver::class.java).intentSender,
            QUIET_WAIT_MS,
        )
    }

    @Throws(IOException::class)
    fun install(apk: File) {
        val installer = packages.packageInstaller
        installer.mySessions.forEach { installer.abandonSession(it.sessionId) }
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
            setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            session.commit(report(id, InstallStatusReceiver::class.java).intentSender)
        }
    }

    private fun report(code: Int, receiver: Class<out BroadcastReceiver>): PendingIntent = PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, receiver),
        // The system fills in the result, so this one has to be mutable. It is explicit, so only we get it.
        PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val QUIET = 0

        /** As long as the time between background checks, so one wait ends as the next begins. */
        const val QUIET_WAIT_MS = 12 * 60 * 60 * 1000L
    }
}
