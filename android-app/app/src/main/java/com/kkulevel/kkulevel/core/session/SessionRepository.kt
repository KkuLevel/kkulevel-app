package com.kkulevel.kkulevel.core.session

import com.kkulevel.kkulevel.core.network.AuthEndpoints
import com.kkulevel.kkulevel.core.network.DeviceEndpoints
import com.kkulevel.kkulevel.core.network.EmailLogin
import com.kkulevel.kkulevel.core.network.EmailSignup
import com.kkulevel.kkulevel.core.network.RegisterDevice
import com.kkulevel.kkulevel.core.network.RemoveDevice
import com.kkulevel.kkulevel.core.network.SessionRestoreToken
import com.kkulevel.kkulevel.core.network.SocialLogin
import com.kkulevel.kkulevel.core.network.kkuApiCall
import com.kkulevel.kkulevel.core.network.KkuApiException

class SessionRepository(
    private val auth: AuthEndpoints,
    private val devices: DeviceEndpoints,
    private val store: SessionStore,
    private val currentDeviceToken: suspend () -> String? = { null },
    private val afterSignIn: suspend () -> Unit = {},
) {
    suspend fun login(credentials: EmailLogin) = begin { auth.login(credentials) }

    suspend fun signup(credentials: EmailSignup) = begin { auth.signup(credentials) }

    suspend fun oauth(provider: String, credentials: SocialLogin) = begin { auth.oauth(provider, credentials) }

    suspend fun restore(): SessionUser? = store.restore { token ->
        try {
            kkuApiCall { auth.me(SessionRestoreToken(token)) }
        } catch (failure: KkuApiException) {
            if (failure.status == 401) null else throw failure
        }
    }

    suspend fun me(): SessionUser = kkuApiCall { auth.me() }

    suspend fun registerDevice(token: String) {
        kkuApiCall { devices.register(RegisterDevice(token, "android")) }
    }

    suspend fun logout() {
        store.end {
            try {
                currentDeviceToken()?.let { token -> kkuApiCall { devices.remove(RemoveDevice(token)) } }
            } catch (_: KkuApiException) {
                // An unavailable device endpoint must not prevent ending the server session.
            }
            kkuApiCall { auth.logout() }
        }
    }

    private suspend fun begin(signIn: suspend () -> SignInResult): SessionUser {
        val result = kkuApiCall(signIn)
        store.install(result)
        afterSignIn()
        return result.user
    }
}
