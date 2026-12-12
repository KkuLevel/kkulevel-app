package com.kkulevel.kkulevel.feature.auth.social

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.kkulevel.kkulevel.feature.auth.SocialCredential
import com.kkulevel.kkulevel.feature.auth.SocialProvider
import com.kkulevel.kkulevel.feature.auth.SocialSignInCancelled
import com.kkulevel.kkulevel.feature.auth.SocialSignInNoAccount
import com.kkulevel.kkulevel.feature.auth.SocialSignInUnavailable

/** Credential Manager 버튼 흐름 (#204). [serverClientId]는 서버 `GOOGLE_CLIENT_IDS`에 있는 웹 클라이언트 ID예요. */
class GoogleSignInClient(private val serverClientId: String) {
    /** [activity]는 Activity context여야 계정 선택 창이 떠요. */
    suspend fun signIn(activity: Context): SocialCredential {
        if (!isConfiguredKey(serverClientId)) throw SocialSignInUnavailable(SocialProvider.GOOGLE)
        val nonce = newNonce()
        val option = GetSignInWithGoogleOption.Builder(serverClientId).setNonce(nonce).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(activity).getCredential(activity, request).credential
        } catch (_: GetCredentialCancellationException) {
            throw SocialSignInCancelled()
        } catch (_: NoCredentialException) {
            throw SocialSignInNoAccount(SocialProvider.GOOGLE)
        }
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "unexpected google credential" }
        return SocialCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, nonce)
    }
}
