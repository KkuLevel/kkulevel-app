package com.kkulevel.kkulevel.core.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Tag
import com.kkulevel.kkulevel.core.session.SessionUser
import com.kkulevel.kkulevel.core.session.SignInResult

@Serializable
class EmailLogin(val email: String, val password: String)

@Serializable
class EmailSignup(val email: String, val password: String, val nickname: String, val termsAgreed: Boolean)

@Serializable
class SocialLogin(val idToken: String, val nonce: String?)

@Serializable
data class RegisterDevice(val token: String, val platform: String)

@Serializable
data class RemoveDevice(val token: String)

class SessionRestoreToken internal constructor(internal val value: String)

interface AuthEndpoints {
    @POST("auth/login")
    suspend fun login(@Body credentials: EmailLogin): SignInResult

    @POST("auth/signup")
    suspend fun signup(@Body credentials: EmailSignup): SignInResult

    @POST("auth/oauth/{provider}")
    suspend fun oauth(@Path("provider") provider: String, @Body credentials: SocialLogin): SignInResult

    @GET("users/me")
    suspend fun me(@Tag restoreToken: SessionRestoreToken? = null): SessionUser

    @POST("auth/logout")
    suspend fun logout()
}

interface DeviceEndpoints {
    @POST("devices")
    suspend fun register(@Body device: RegisterDevice)

    @HTTP(method = "DELETE", path = "devices", hasBody = true)
    suspend fun remove(@Body device: RemoveDevice)
}
