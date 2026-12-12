package com.kkulevel.kkulevel.feature.auth

import com.kkulevel.kkulevel.data.model.AccountInputRules

/** 서버(`auth/dto/AuthDtos.kt`, `auth/domain/Nickname.kt`)와 같은 입력 규칙이에요. 이메일·비밀번호는 12-A·12-B와 같이 써요. */
object AuthRules {
    const val EMAIL_MAX = AccountInputRules.EMAIL_MAX
    const val PASSWORD_MAX = AccountInputRules.PASSWORD_MAX
    const val NICKNAME_MIN = 2
    const val NICKNAME_MAX = 10

    fun isEmail(value: String): Boolean = AccountInputRules.isEmail(value)

    fun isPassword(value: String): Boolean = AccountInputRules.isPassword(value)

    fun fitsPasswordBytes(value: String): Boolean = AccountInputRules.fitsPasswordBytes(value)

    /** 서버도 앞뒤 공백을 지운 뒤 `String.length`로 세요. */
    fun isNickname(value: String): Boolean = value.trim().length in NICKNAME_MIN..NICKNAME_MAX
}

/** 닉네임이 없으면 `is_new`가 아니어도 01-C로 보내요. 01-C를 끝내지 않고 앱을 끈 사람이 있어요. */
fun destinationAfterLogin(user: AuthUser, invite: PendingInviteCode): AuthDestination =
    when {
        user.isNew || user.nickname.isNullOrBlank() -> AuthDestination.Nickname
        !user.onboarded -> AuthDestination.OnboardingIntro
        else -> homeOrInvite(invite)
    }

/** 홈으로 갈 때 보관한 초대 코드가 있으면 04-B로 보내고 코드를 지워요. */
fun homeOrInvite(invite: PendingInviteCode): AuthDestination {
    val code = invite.peek() ?: return AuthDestination.Home
    invite.clear()
    return AuthDestination.JoinInvite(code)
}
