package com.kkulevel.kkulevel.feature.settings.di

import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.feature.settings.data.FakeSettingsRepository
import com.kkulevel.kkulevel.feature.settings.data.ServerSettingsRepository
import com.kkulevel.kkulevel.feature.settings.data.SettingsApi
import com.kkulevel.kkulevel.feature.settings.data.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Provider
import javax.inject.Singleton

/** `BuildConfig.USE_FAKE_DATA`가 true면 가짜, 아니면 서버 구현을 써요 */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    private const val FAKE_LATENCY_MILLIS = 300L

    @Provides
    @Singleton
    fun provideSettingsApi(retrofit: Retrofit): SettingsApi = retrofit.create(SettingsApi::class.java)

    @Provides
    @Singleton
    fun provideSettingsRepository(api: Provider<SettingsApi>): SettingsRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakeSettingsRepository(latencyMillis = FAKE_LATENCY_MILLIS)
        } else {
            ServerSettingsRepository(api.get())
        }
}
