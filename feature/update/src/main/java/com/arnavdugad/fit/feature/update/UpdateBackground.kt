package com.arnavdugad.fit.feature.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface UpdaterEntry {
    fun updater(): Updater
}

private fun updater(context: Context) =
    EntryPointAccessors.fromApplication(context.applicationContext, UpdaterEntry::class.java).updater()

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        updater(applicationContext).refreshInBackground()
        // A failure waits for the next turn. Retrying sooner would only cost battery.
        return Result.success()
    }

    companion object {
        private const val NAME = "update"
        private const val EVERY_HOURS = 12L

        internal fun schedule(context: Context, mode: UpdateMode) {
            val work = WorkManager.getInstance(context)
            if (mode == UpdateMode.Manual) {
                work.cancelUniqueWork(NAME)
                return
            }
            val quiet = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(EVERY_HOURS, TimeUnit.HOURS).setConstraints(quiet).build()
            work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

/** Android reports here while it installs. */
class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            updater(context).onInstallResult(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
            return
        }
        val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            context.startActivity(confirm)
        } else {
            updater(context).state.value.offer?.let { UpdateNotices(context).ready(it, confirm) }
        }
    }
}

/** Android calls this when nobody is using the app, even if our process had been cleared from memory. */
class QuietMomentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val answer = IntentCompat.getParcelableExtra(
            intent, PackageInstaller.EXTRA_INSTALL_CONSTRAINTS_RESULT, PackageInstaller.InstallConstraintsResult::class.java,
        )
        if (answer?.areAllConstraintsSatisfied() == true) finishLater { updater(context).onQuietMoment() }
    }
}

private fun BroadcastReceiver.finishLater(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } finally {
            result.finish()
        }
    }
}

/** Runs in the new version, straight after an update. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) finishLater { updater(context).onUpdated() }
    }
}

internal class UpdateNotices(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ready(offer: UpdateManifest, open: Intent? = null) = show(
        context.getString(R.string.update_notify_ready_title, offer.versionName),
        context.getString(R.string.update_notify_ready_text),
        open,
    )

    fun clear() = manager.cancel(ID)

    fun done(version: String) = show(
        context.getString(R.string.update_notify_done_title, version),
        context.getString(R.string.update_notify_done_text),
        null,
    )

    private fun show(title: String, text: String, open: Intent?) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val target = open ?: context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(context, 1, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
            .build()
        manager.notify(ID, notification)
    }

    private companion object {
        const val CHANNEL = "updates"
        const val ID = 10
    }
}
