package com.arnavdugad.fit.core.health

import android.content.Context
import android.health.connect.DeviceDataSource
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.os.Build
import android.os.OutcomeReceiver
import android.os.ext.SdkExtensions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume

/** The phone's own counter before June 2026. It still holds the older days. */
private const val OLD_PHONE_SOURCE = "android"
private const val DEVICE_SOURCE_EXTENSION = 22

/** The names under which this phone's own step counter files its records. */
class PhoneSource @Inject constructor(@ApplicationContext private val context: Context) {
    /**
     * Newer phone steps are filed under a name that is different for every app and device. Ask for
     * the name; never store or hard-code it.
     */
    suspend fun names(): Set<String> = setOfNotNull(current(), OLD_PHONE_SOURCE)

    private suspend fun current(): String? {
        if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) < DEVICE_SOURCE_EXTENSION) return null
        val manager = context.getSystemService(HealthConnectManager::class.java) ?: return null
        return suspendCancellableCoroutine { waiting ->
            manager.getCurrentDeviceDataSource(
                context.mainExecutor,
                object : OutcomeReceiver<DeviceDataSource, HealthConnectException> {
                    override fun onResult(result: DeviceDataSource) = waiting.resume(result.deviceDataOrigin.packageName)
                    override fun onError(error: HealthConnectException) = waiting.resume(null)
                },
            )
        }
    }
}
