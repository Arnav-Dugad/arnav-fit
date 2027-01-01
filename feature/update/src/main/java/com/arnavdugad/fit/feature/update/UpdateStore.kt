package com.arnavdugad.fit.feature.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.updatePreferences by preferencesDataStore("updates")

internal class UpdateStore(context: Context) {
    private val store = context.updatePreferences

    val mode: Flow<UpdateMode> = store.data.map { saved ->
        UpdateMode.entries.find { it.name == saved[Mode] } ?: UpdateMode.Ask
    }
    val checkedAt: Flow<Long?> = store.data.map { it[CheckedAt] }

    suspend fun setMode(mode: UpdateMode) = store.edit { it[Mode] = mode.name }.let { }

    suspend fun checked(now: Long) = store.edit { it[CheckedAt] = now }.let { }

    /** Kept across the update, so the new version can say what changed. */
    suspend fun installing(offer: UpdateManifest) = store.edit { it[Pending] = offer.toJson() }.let { }

    suspend fun pending(): UpdateManifest? = store.data.first()[Pending]?.let { parseManifest(it, allowPlainHttp = true) }

    suspend fun clearPending() = store.edit { it.remove(Pending) }.let { }

    private companion object {
        val Mode = stringPreferencesKey("mode")
        val CheckedAt = longPreferencesKey("checked_at")
        val Pending = stringPreferencesKey("pending")
    }
}
