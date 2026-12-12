package com.kkulevel.kkulevel.core.di

import android.content.Context
import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.network.AuthEndpoints
import com.kkulevel.kkulevel.core.network.DeviceEndpoints
import com.kkulevel.kkulevel.core.network.KkuNetwork
import com.kkulevel.kkulevel.push.KkuNotificationPrompt
import com.kkulevel.kkulevel.push.KkuPushCoordinator
import com.kkulevel.kkulevel.core.session.EncryptedTokenPersistence
import com.kkulevel.kkulevel.core.session.SessionRepository
import com.kkulevel.kkulevel.core.session.SessionStore
import javax.inject.Provider
import com.kkulevel.kkulevel.data.repository.PhotoRepository
import com.kkulevel.kkulevel.data.repository.FeedbackRepository
import com.kkulevel.kkulevel.feature.notifications.data.NotificationRepository
import com.kkulevel.kkulevel.feature.onboarding.OnboardingStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import retrofit2.Retrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class KkuApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object KkuServicesModule {
    @Provides
    @Singleton
    @KkuApplicationScope
    fun scope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Provides
    @Singleton
    fun sessions(
        @ApplicationContext context: Context,
        photos: Provider<PhotoRepository>,
        feedback: Provider<FeedbackRepository>,
        onboarding: Provider<OnboardingStore>,
        notifications: Provider<NotificationRepository>,
    ): SessionStore = SessionStore(EncryptedTokenPersistence(context)) {
        photos.get().clearAccountState()
        feedback.get().clearAccountState()
        onboarding.get().clear()
        notifications.get().clearAccountState()
    }

    @Provides
    @Singleton
    fun network(sessions: SessionStore, @KkuApplicationScope scope: CoroutineScope): KkuNetwork =
        KkuNetwork(BuildConfig.API_BASE_URL, sessions, scope)

    @Provides
    @Singleton
    fun retrofit(network: KkuNetwork): Retrofit = network.retrofit

    @Provides
    @Singleton
    fun auth(retrofit: Retrofit): AuthEndpoints = retrofit.create(AuthEndpoints::class.java)

    @Provides
    @Singleton
    fun devices(retrofit: Retrofit): DeviceEndpoints = retrofit.create(DeviceEndpoints::class.java)

    @Provides
    @Singleton
    fun images(
        @ApplicationContext context: Context,
        network: KkuNetwork,
        sessions: SessionStore,
        @KkuApplicationScope scope: CoroutineScope,
    ): AuthenticatedImages = AuthenticatedImages(context, network, sessions, scope)

    @Provides
    @Singleton
    fun push(
        @ApplicationContext context: Context,
        sessions: SessionStore,
        devices: DeviceEndpoints,
        @KkuApplicationScope scope: CoroutineScope,
    ): KkuPushCoordinator = KkuPushCoordinator(context, sessions, devices, scope)

    @Provides
    @Singleton
    fun notificationPrompt(@ApplicationContext context: Context, push: KkuPushCoordinator): KkuNotificationPrompt =
        KkuNotificationPrompt(context, push)

    @Provides
    @Singleton
    fun sessionRepository(
        auth: AuthEndpoints,
        devices: DeviceEndpoints,
        sessions: SessionStore,
        push: KkuPushCoordinator,
    ): SessionRepository = SessionRepository(
        auth, devices, sessions, currentDeviceToken = push::currentToken, afterSignIn = { push.sync() },
    )
}
