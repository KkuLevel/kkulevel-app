package com.kkulevel.kkulevel.core.session

import kotlinx.serialization.Serializable

@Serializable
data class SessionUser(
    val id: Long,
    val nickname: String? = null,
    val onboarded: Boolean = false,
    val isNew: Boolean = false,
    val profileImagePath: String? = null,
)

@Serializable
data class SignInResult(val accessToken: String, val user: SessionUser)

enum class SignedInDestination { Nickname, Onboarding, Home }

fun signedInDestination(user: SessionUser): SignedInDestination = when {
    user.isNew || user.nickname.isNullOrBlank() -> SignedInDestination.Nickname
    !user.onboarded -> SignedInDestination.Onboarding
    else -> SignedInDestination.Home
}
