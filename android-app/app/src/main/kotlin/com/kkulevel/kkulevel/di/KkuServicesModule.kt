package com.kkulevel.kkulevel.di

import android.content.Context
import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.images.AuthenticatedImages
import com.kkulevel.kkulevel.network.AuthEndpoints
import com.kkulevel.kkulevel.network.DeviceEndpoints
import com.kkulevel.kkulevel.network.KkuNetwork
import com.kkulevel.kkulevel.push.KkuNotificationPrompt
import com.kkulevel.kkulevel.push.KkuPushCoordinator
import com.kkulevel.kkulevel.session.EncryptedTokenPersistence
import com.kkulevel.kkulevel.session.SessionRepository
import com.kkulevel.kkulevel.session.SessionStore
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
    fun sessions(@ApplicationContext context: Context): SessionStore = SessionStore(EncryptedTokenPersistence(context))

    @Provides
    @Singleton
    fun network(sessions: SessionStore, @KkuApplicationScope scope: CoroutineScope): KkuNetwork =
        KkuNetwork(BuildConfig.API_BASE_URL, sessions, scope)

    @Provides
    @Singleton
    fun auth(network: KkuNetwork): AuthEndpoints = network.retrofit.create(AuthEndpoints::class.java)

    @Provides
    @Singleton
    fun devices(network: KkuNetwork): DeviceEndpoints = network.retrofit.create(DeviceEndpoints::class.java)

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
