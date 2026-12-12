package com.kkulevel.kkulevel.core.di

import com.kkulevel.kkulevel.core.network.EmailLogin
import com.kkulevel.kkulevel.core.network.EmailSignup
import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.SocialLogin
import com.kkulevel.kkulevel.core.network.kkuApiCall
import com.kkulevel.kkulevel.core.session.SessionRepository
import com.kkulevel.kkulevel.core.session.SessionStore
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.data.fake.FakeApiException
import com.kkulevel.kkulevel.data.model.RatingItem
import com.kkulevel.kkulevel.data.model.UpdateMeRequest
import com.kkulevel.kkulevel.data.repository.OnboardingRepository
import com.kkulevel.kkulevel.feature.auth.ApiFailure
import com.kkulevel.kkulevel.feature.auth.AuthSession
import com.kkulevel.kkulevel.feature.auth.AuthUser
import com.kkulevel.kkulevel.feature.auth.PendingInviteCode
import com.kkulevel.kkulevel.feature.auth.SocialCredential
import com.kkulevel.kkulevel.feature.auth.SocialProvider
import com.kkulevel.kkulevel.feature.onboarding.OnboardingData
import com.kkulevel.kkulevel.feature.onboarding.OnboardingStore
import com.kkulevel.kkulevel.feature.onboarding.Outfit
import com.kkulevel.kkulevel.feature.onboarding.OutfitSet
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ScreenDataModule {
    @Provides
    @Singleton
    fun authSession(
        repository: SessionRepository,
        profiles: OnboardingRepository,
        sessions: SessionStore,
    ): AuthSession = object : AuthSession {
        override suspend fun loginWithEmail(email: String, password: String): AuthUser =
            authCall { repository.login(EmailLogin(email, password)).asAuthUser() }

        override suspend fun signup(email: String, password: String, nickname: String): AuthUser =
            authCall { repository.signup(EmailSignup(email, password, nickname, true)).asAuthUser() }

        override suspend fun loginWithSocial(provider: SocialProvider, credential: SocialCredential): AuthUser =
            authCall { repository.oauth(provider.id, SocialLogin(credential.idToken, credential.nonce)).asAuthUser() }

        override suspend fun updateNickname(nickname: String): AuthUser = authCall {
            val session = sessions.state.value ?: throw ApiFailure("UNAUTHORIZED")
            val user = kkuApiCall { profiles.updateMe(UpdateMeRequest(nickname = nickname, termsAgreed = true)) }
            val updated = session.user.copy(
                nickname = user.nickname, onboarded = user.onboarded,
                profileImagePath = user.profileImagePath, isNew = false,
            )
            sessions.updateUser(session, updated)
            updated.asAuthUser()
        }
    }

    @Provides
    @Singleton
    fun inviteCode(sessions: SessionStore): PendingInviteCode = object : PendingInviteCode {
        override fun peek(): String? = sessions.pendingInvite.value
        override fun clear() = sessions.keepInvite(null)
    }

    @Provides
    @Singleton
    fun onboarding(repository: OnboardingRepository, sessions: SessionStore): OnboardingStore =
        OnboardingStore(object : OnboardingData {
            override suspend fun fetchOutfits(): OutfitSet = authCall {
                val response = kkuApiCall { repository.getOutfits() }
                OutfitSet(
                    response.items.map { Outfit(it.id, it.imageUrl, it.tags, it.displayOrder) },
                    response.levelLabels.associate { it.level to it.label },
                )
            }

            override suspend fun submitRatings(scores: Map<Long, Int>): Double = authCall {
                val session = sessions.state.value ?: throw ApiFailure("UNAUTHORIZED")
                val result = kkuApiCall { repository.submitRatings(scores.map { RatingItem(it.key, it.value) }) }
                sessions.updateUser(session, session.user.copy(onboarded = true))
                result.meanOffset
            }
        })
}

private fun SessionUser.asAuthUser() = AuthUser(id, nickname, onboarded, isNew)

private suspend fun <T> authCall(block: suspend () -> T): T = try {
    block()
} catch (failure: KkuApiException) {
    throw ApiFailure(failure.code)
} catch (failure: FakeApiException) {
    throw ApiFailure(failure.code)
}
