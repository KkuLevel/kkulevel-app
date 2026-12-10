package com.kkulevel.kkulevel.feature.auth

import kotlinx.coroutines.CompletableDeferred

// TODO(#184): 앱 프로젝트에서 ViewModel 테스트를 돌리려면 `kotlinx-coroutines-test`의 MainDispatcherRule이 필요해요

class FakeAuthSession : AuthSession {
    var user = AuthUser(id = 1, nickname = "꾸밈초보", onboarded = true)
    var failure: Exception? = null

    /** 넣으면 완료할 때까지 응답을 미뤄요. */
    var gate: CompletableDeferred<Unit>? = null
    val calls = mutableListOf<String>()

    override suspend fun loginWithEmail(email: String, password: String) = respond("login $email")

    override suspend fun signup(email: String, password: String, nickname: String) =
        respond("signup $email $nickname")

    override suspend fun loginWithSocial(provider: SocialProvider, credential: SocialCredential) =
        respond("oauth ${provider.id}")

    override suspend fun updateNickname(nickname: String) = respond("nickname $nickname")

    private suspend fun respond(call: String): AuthUser {
        calls += call
        gate?.await()
        failure?.let { throw it }
        return user
    }
}

class FakeInvite(var code: String? = null) : PendingInviteCode {
    override fun peek() = code

    override fun clear() {
        code = null
    }
}
