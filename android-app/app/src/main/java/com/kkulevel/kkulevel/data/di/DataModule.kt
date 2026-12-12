package com.kkulevel.kkulevel.data.di

import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.fake.FakeFeedbackRepository
import com.kkulevel.kkulevel.data.fake.FakeOnboardingRepository
import com.kkulevel.kkulevel.data.fake.FakePhotoRepository
import com.kkulevel.kkulevel.data.remote.AppointmentApi
import com.kkulevel.kkulevel.data.remote.FeedbackApi
import com.kkulevel.kkulevel.data.remote.OnboardingApi
import com.kkulevel.kkulevel.data.remote.PhotoApi
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.FeedbackRepository
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import com.kkulevel.kkulevel.data.server.ServerAppointmentRepository
import com.kkulevel.kkulevel.data.server.ServerFeedbackRepository
import com.kkulevel.kkulevel.data.server.ServerOnboardingRepository
import com.kkulevel.kkulevel.data.server.ServerPhotoRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Provider
import javax.inject.Singleton

/**
 * 저장소를 묶어요. `BuildConfig.USE_FAKE_DATA`가 true면 가짜, 아니면 서버 구현을 써요.
 * 고르지 않은 쪽은 만들지 않도록 서비스 인터페이스를 [Provider]로 받아요.
 * 화면끼리 사진·피드백 상태를 같이 보도록 저장소는 모두 `@Singleton`이에요.
 */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /** 서버 응답을 기다리는 느낌을 내는 가짜 지연이에요 */
    private const val FAKE_LATENCY_MILLIS = 300L

    @Provides
    @Singleton
    fun provideAppointmentApi(retrofit: Retrofit): AppointmentApi = retrofit.create(AppointmentApi::class.java)

    @Provides
    @Singleton
    fun providePhotoApi(retrofit: Retrofit): PhotoApi = retrofit.create(PhotoApi::class.java)

    @Provides
    @Singleton
    fun provideFeedbackApi(retrofit: Retrofit): FeedbackApi = retrofit.create(FeedbackApi::class.java)

    @Provides
    @Singleton
    fun provideOnboardingApi(retrofit: Retrofit): OnboardingApi = retrofit.create(OnboardingApi::class.java)

    @Provides
    @Singleton
    fun provideAppointmentRepository(api: Provider<AppointmentApi>): AppointmentRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakeAppointmentRepository(latencyMillis = FAKE_LATENCY_MILLIS)
        } else {
            ServerAppointmentRepository(api.get())
        }

    @Provides
    @Singleton
    fun providePhotoRepository(api: Provider<PhotoApi>): PhotoRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakePhotoRepository(latencyMillis = FAKE_LATENCY_MILLIS)
        } else {
            ServerPhotoRepository(api.get())
        }

    @Provides
    @Singleton
    fun provideFeedbackRepository(api: Provider<FeedbackApi>): FeedbackRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakeFeedbackRepository(latencyMillis = FAKE_LATENCY_MILLIS)
        } else {
            ServerFeedbackRepository(api.get())
        }

    @Provides
    @Singleton
    fun provideOnboardingRepository(api: Provider<OnboardingApi>): OnboardingRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakeOnboardingRepository(latencyMillis = FAKE_LATENCY_MILLIS)
        } else {
            ServerOnboardingRepository(api.get())
        }
}
