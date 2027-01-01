package com.arnavdugad.fit.core.account

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/** Android shows messages itself when the app is closed. This runs when the app is open. */
@AndroidEntryPoint
class PushService : FirebaseMessagingService() {
    @Inject lateinit var account: Account

    override fun onMessageReceived(message: RemoteMessage) {
        account.onPush()
        val note = message.notification ?: return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        createPushChannel(this)
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val shown = NotificationCompat.Builder(this, getString(R.string.push_channel_id))
            .setSmallIcon(R.drawable.ic_push)
            .setContentTitle(note.title)
            .setContentText(note.body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(message.messageId.hashCode(), shown)
    }

    /** Called on a background thread that Android keeps alive until this returns. */
    override fun onRegistered(installationId: String) = runBlocking {
        try {
            account.onRegistered(installationId)
        } catch (_: AccountException) {
            // Firebase confirms the id again when the app next starts, and that sends it.
        }
    }
}

internal fun createPushChannel(context: Context) {
    val channel = NotificationChannel(
        context.getString(R.string.push_channel_id), context.getString(R.string.push_channel), NotificationManager.IMPORTANCE_DEFAULT,
    )
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}
