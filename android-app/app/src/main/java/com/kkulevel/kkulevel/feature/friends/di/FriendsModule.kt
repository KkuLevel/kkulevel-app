package com.kkulevel.kkulevel.feature.friends.di

import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.feature.friends.data.FakeFriendRepository
import com.kkulevel.kkulevel.feature.friends.data.FriendApi
import com.kkulevel.kkulevel.feature.friends.data.FriendRepository
import com.kkulevel.kkulevel.feature.friends.data.ServerFriendRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Provider
import javax.inject.Singleton

/** `BuildConfig.USE_FAKE_DATA`가 true면 가짜, 아니면 서버 친구 저장소를 연결해요 */
@Module
@InstallIn(SingletonComponent::class)
object FriendsModule {
    @Provides
    @Singleton
    fun provideFriendApi(retrofit: Retrofit): FriendApi = retrofit.create(FriendApi::class.java)

    @Provides
    @Singleton
    fun provideFriendRepository(api: Provider<FriendApi>): FriendRepository =
        if (BuildConfig.USE_FAKE_DATA) {
            FakeFriendRepository(latencyMillis = 300L)
        } else {
            ServerFriendRepository(api.get())
        }
}
