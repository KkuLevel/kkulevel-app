package com.kkulevel.kkulevel.feature.friends.di

import com.kkulevel.kkulevel.feature.friends.data.FakeFriendRepository
import com.kkulevel.kkulevel.feature.friends.data.FriendRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 서버 API가 생기기 전까지 가짜 저장소를 연결해요 */
@Module
@InstallIn(SingletonComponent::class)
object FriendsModule {
    @Provides
    @Singleton
    fun provideFriendRepository(): FriendRepository = FakeFriendRepository(latencyMillis = 300L)
}
