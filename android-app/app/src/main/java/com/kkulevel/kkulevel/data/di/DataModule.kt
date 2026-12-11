package com.kkulevel.kkulevel.data.di

import com.kkulevel.kkulevel.data.fake.FakeAppointmentRepository
import com.kkulevel.kkulevel.data.fake.FakeFeedbackRepository
import com.kkulevel.kkulevel.data.fake.FakeOnboardingRepository
import com.kkulevel.kkulevel.data.fake.FakePhotoRepository
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import com.kkulevel.kkulevel.data.repository.FeedbackRepository
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 저장소를 묶어요. 서버 구현이 아직 없어서 가짜만 연결해요.
 * 서버 구현이 생기면 각 함수에서 `if (BuildConfig.USE_FAKE_DATA) Fake... else 서버 구현`으로 고르세요.
 * 화면끼리 사진·피드백 상태를 같이 보도록 모두 `@Singleton`이에요.
 */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /** 서버 응답을 기다리는 느낌을 내는 가짜 지연이에요 */
    private const val FAKE_LATENCY_MILLIS = 300L

    @Provides
    @Singleton
    fun provideAppointmentRepository(): AppointmentRepository = FakeAppointmentRepository(latencyMillis = FAKE_LATENCY_MILLIS)

    @Provides
    @Singleton
    fun providePhotoRepository(): PhotoRepository = FakePhotoRepository(latencyMillis = FAKE_LATENCY_MILLIS)

    @Provides
    @Singleton
    fun provideFeedbackRepository(): FeedbackRepository = FakeFeedbackRepository(latencyMillis = FAKE_LATENCY_MILLIS)

    @Provides
    @Singleton
    fun provideOnboardingRepository(): OnboardingRepository = FakeOnboardingRepository(latencyMillis = FAKE_LATENCY_MILLIS)
}
