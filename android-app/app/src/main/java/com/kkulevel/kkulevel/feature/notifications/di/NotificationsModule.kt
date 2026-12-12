package com.kkulevel.kkulevel.feature.notifications.di

import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.feature.notifications.data.FakeNotificationRepository
import com.kkulevel.kkulevel.feature.notifications.data.NotificationApi
import com.kkulevel.kkulevel.feature.notifications.data.NotificationRepository
import com.kkulevel.kkulevel.feature.notifications.data.ServerNotificationRepository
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
object NotificationsModule {
    private const val FAKE_LATENCY_MILLIS = 300L

    @Provides
    @Singleton
    fun provideNotificationApi(retrofit: Retrofit): NotificationApi = retrofit.create(NotificationApi::class.java)

    @Provides
    @Singleton
    fun provideNotificationRepository(api: Provider<NotificationApi>): NotificationRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakeNotificationRepository(latencyMillis = FAKE_LATENCY_MILLIS)
        } else {
            ServerNotificationRepository(api.get())
        }
}
