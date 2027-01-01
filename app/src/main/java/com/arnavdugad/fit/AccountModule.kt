package com.arnavdugad.fit

import android.content.Context
import com.arnavdugad.fit.core.account.AccountConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal object AccountModule {
    @Provides
    fun config(@ApplicationContext context: Context) = AccountConfig(
        serverUrl = "https://arnav-fit.arnavd.workers.dev",
        webClientId = context.getString(R.string.default_web_client_id),
        anonymous = BuildConfig.TEST_ANONYMOUS,
    )
}
