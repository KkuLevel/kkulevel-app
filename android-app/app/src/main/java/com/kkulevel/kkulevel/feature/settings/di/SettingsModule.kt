package com.kkulevel.kkulevel.feature.settings.di

import com.kkulevel.kkulevel.feature.settings.data.FakeSettingsRepository
import com.kkulevel.kkulevel.feature.settings.data.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 설정 API가 아직 없어서 가짜만 연결해요. 서버 구현이 생기면 여기서 바꿔요 */
@Module
@InstallIn(SingletonComponent::class)
object SettingsModule {
    private const val FAKE_LATENCY_MILLIS = 300L

    @Provides
    @Singleton
    fun provideSettingsRepository(): SettingsRepository = FakeSettingsRepository(latencyMillis = FAKE_LATENCY_MILLIS)
}
