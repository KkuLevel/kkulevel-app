package com.kkulevel.kkulevel.feature.auth

/*
 * 임시 계약. 공통 작업(#190 세션·네트워크, #191 API 모델)이 병합되면 그쪽 타입으로 바꿔요.
 * 화면과 ViewModel은 여기 이름에만 기대요.
 */

data class AuthUser(
    val id: Long,
    val nickname: String?,
    val onboarded: Boolean,
    val isNew: Boolean = false,
)

/** [id]는 `POST /auth/oauth/{provider}`의 경로 값이에요. */
enum class SocialProvider(val id: String, val label: String) {
    KAKAO("kakao", "카카오"),
    GOOGLE("google", "Google"),
}

/** [idToken]은 비밀값처럼 다뤄요. 로그나 화면에 남기지 않아요. */
class SocialCredential(val idToken: String, val nonce: String?)

/** 사용자가 SDK 로그인 창을 닫았어요. 안내 없이 화면을 그대로 둬요. */
class SocialSignInCancelled : Exception()

/** 기기에 고를 수 있는 계정이 없어요. 다시 눌러도 같으니 계정을 추가하라고 안내해요. */
class SocialSignInNoAccount(val provider: SocialProvider) : Exception()

/** 이 빌드에 제공자 키가 없어요. */
class SocialSignInUnavailable(val provider: SocialProvider) : Exception()

/** 서버의 `error.code`. 응답이 없으면 [NETWORK], 시간 초과면 [TIMEOUT]이에요. */
class ApiFailure(val code: String) : Exception(code) {
    companion object {
        const val NETWORK = "NETWORK_ERROR"
        const val TIMEOUT = "TIMEOUT"
    }
}

/** 실패하면 [ApiFailure]를 던져요. 성공하면 토큰 저장까지 끝난 상태예요 (#190). */
interface AuthSession {
    suspend fun loginWithEmail(email: String, password: String): AuthUser

    suspend fun signup(email: String, password: String, nickname: String): AuthUser

    suspend fun loginWithSocial(provider: SocialProvider, credential: SocialCredential): AuthUser

    /** `PATCH /users/me` `{nickname, terms_agreed: true}` */
    suspend fun updateNickname(nickname: String): AuthUser
}

/** 초대 코드로 들어온 사람의 코드 보관 (#190). 계정이 바뀌면 지워져요. */
interface PendingInviteCode {
    fun peek(): String?

    fun clear()
}

/** 로그인·가입·닉네임 저장 뒤에 갈 곳. */
sealed interface AuthDestination {
    data object Nickname : AuthDestination

    data object OnboardingIntro : AuthDestination

    data object Home : AuthDestination

    /** 04-B에 코드를 채워서 열어요. */
    data class JoinInvite(val code: String) : AuthDestination
}
