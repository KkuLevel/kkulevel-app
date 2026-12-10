package com.kkulevel.kkulevel.session

import com.kkulevel.kkulevel.network.AuthEndpoints
import com.kkulevel.kkulevel.network.DeviceEndpoints
import com.kkulevel.kkulevel.network.EmailLogin
import com.kkulevel.kkulevel.network.EmailSignup
import com.kkulevel.kkulevel.network.RegisterDevice
import com.kkulevel.kkulevel.network.RemoveDevice
import com.kkulevel.kkulevel.network.SocialLogin
import com.kkulevel.kkulevel.network.kkuApiCall
import com.kkulevel.kkulevel.network.KkuApiException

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

    private suspend fun begin(signIn: suspend () -> SignInResult): SignedInDestination {
        val result = kkuApiCall(signIn)
        store.install(result)
        afterSignIn()
        return signedInDestination(result.user)
    }
}
