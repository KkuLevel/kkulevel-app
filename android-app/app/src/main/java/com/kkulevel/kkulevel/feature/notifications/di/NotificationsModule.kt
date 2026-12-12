package com.kkulevel.kkulevel.feature.notifications.di

import com.kkulevel.kkulevel.feature.notifications.data.FakeNotificationRepository
import com.kkulevel.kkulevel.feature.notifications.data.NotificationRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 서버 API가 생기기 전까지 가짜 저장소를 연결해요. 서버 구현이 생기면 여기서 바꿔요 */
@Module
@InstallIn(SingletonComponent::class)
object NotificationsModule {
    private const val FAKE_LATENCY_MILLIS = 300L

    @Provides
    @Singleton
    fun provideNotificationRepository(): NotificationRepository = FakeNotificationRepository(latencyMillis = FAKE_LATENCY_MILLIS)
}
