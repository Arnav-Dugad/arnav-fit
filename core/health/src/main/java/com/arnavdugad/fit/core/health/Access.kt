package com.arnavdugad.fit.core.health

import android.content.Context
import android.content.Intent
import androidx.health.connect.client.HealthConnectClient

/**
 * Health Connect's first page. It lists this app, and its switches are one tap further. Android keeps
 * the page with the switches itself (`MANAGE_HEALTH_PERMISSIONS`) for system apps only.
 */
fun Context.openHealthAccess() = startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
