package com.kkulevel.kkulevel.feature.auth.social

import android.content.Context
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.KakaoSdk
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import com.kkulevel.kkulevel.feature.auth.SocialCredential
import com.kkulevel.kkulevel.feature.auth.SocialProvider
import com.kkulevel.kkulevel.feature.auth.SocialSignInCancelled
import com.kkulevel.kkulevel.feature.auth.SocialSignInUnavailable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

/** `Application.onCreate`에서 한 번 불러요. 키가 없는 빌드는 건너뛰어요. */
fun initKakao(context: Context, nativeAppKey: String) {
    if (isConfiguredKey(nativeAppKey)) KakaoSdk.init(context, nativeAppKey)
}

/**
 * Kakao Android SDK v2 (#205). 카카오톡이 있으면 카카오톡으로, 없거나 실패하면(취소 제외) 카카오계정으로 로그인해요.
 */
class KakaoSignInClient(private val nativeAppKey: String) {
    suspend fun signIn(activity: Context): SocialCredential {
        if (!isConfiguredKey(nativeAppKey)) throw SocialSignInUnavailable(SocialProvider.KAKAO)
        val nonce = newNonce()
        val client = UserApiClient.instance
        val withAccount: suspend () -> OAuthToken = {
            awaitToken { client.loginWithKakaoAccount(activity, nonce = nonce, callback = it) }
        }
        // TODO(#205): 컴파일 전이에요. 쓰는 SDK 버전에 `nonce` 파라미터가 있는지 확인하고, 없으면 빼고 PR에 적어요
        val token = try {
            if (client.isKakaoTalkLoginAvailable(activity)) {
                try {
                    awaitToken { client.loginWithKakaoTalk(activity, nonce = nonce, callback = it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e.isUserCancel()) throw e
                    withAccount()
                }
            } else {
                withAccount()
            }
        } catch (e: ClientError) {
            if (e.isUserCancel()) throw SocialSignInCancelled()
            throw e
        }
        // 콘솔에서 OpenID Connect를 켜야 ID Token이 와요
        val idToken = checkNotNull(token.idToken) { "kakao did not return an id token" }
        return SocialCredential(idToken, nonce)
    }

    private fun Throwable.isUserCancel() = this is ClientError && reason == ClientErrorCause.Cancelled

    private suspend fun awaitToken(start: ((OAuthToken?, Throwable?) -> Unit) -> Unit): OAuthToken =
        suspendCancellableCoroutine { continuation ->
            start { token, error ->
                when {
                    error != null -> continuation.resumeWithException(error)
                    token != null -> continuation.resume(token)
                    else -> continuation.resumeWithException(IllegalStateException("kakao returned nothing"))
                }
            }
        }
}
