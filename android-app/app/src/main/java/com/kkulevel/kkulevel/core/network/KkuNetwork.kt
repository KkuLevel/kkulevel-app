package com.kkulevel.kkulevel.core.network

import com.kkulevel.kkulevel.core.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

class KkuApiException(val code: String, val status: Int? = null, cause: Throwable? = null) :
    Exception(code, cause)

suspend fun <T> kkuApiCall(request: suspend () -> T): T {
    return try {
        request()
    } catch (failure: HttpException) {
        val code = runCatching {
            val raw = failure.response()?.errorBody()?.string() ?: return@runCatching null
            KkuNetworkJson.decodeFromString<ApiErrorEnvelope>(raw).error.code
        }.getOrNull() ?: "HTTP_${failure.code()}"
        throw KkuApiException(code, failure.code(), failure)
    } catch (failure: SocketTimeoutException) {
        throw KkuApiException("TIMEOUT", cause = failure)
    } catch (failure: SerializationException) {
        throw KkuApiException("INVALID_RESPONSE", cause = failure)
    } catch (failure: IOException) {
        throw KkuApiException("NETWORK_ERROR", cause = failure)
    }
}

class KkuNetwork(baseUrl: String, sessions: SessionStore, scope: CoroutineScope) {
    val baseUrl: HttpUrl = "${baseUrl.trimEnd('/')}/".toHttpUrl()
    val http: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(SessionInterceptor(this.baseUrl, sessions, scope))
        .build()

    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(this.baseUrl)
        .client(http)
        .addConverterFactory(KkuNetworkJson.asConverterFactory("application/json".toMediaType()))
        .build()
}

internal class SessionInterceptor(
    private val origin: HttpUrl,
    private val sessions: SessionStore,
    private val scope: CoroutineScope,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val input = chain.request()
        val path = input.url.encodedPath
        val public = path == "/auth/login" || path == "/auth/signup" || path.startsWith("/auth/oauth/")
        val sameOrigin = input.url.host == origin.host && input.url.port == origin.port && input.url.scheme == origin.scheme
        val session = if (sameOrigin && !public) sessions.snapshot() else null
        val restoreToken = if (sameOrigin && path == "/users/me" && input.method == "GET") {
            input.tag(SessionRestoreToken::class.java)?.value
        } else {
            null
        }
        val token = restoreToken ?: session?.token
        val request = input.newBuilder().removeHeader("Authorization").apply {
            if (token != null) header("Authorization", "Bearer $token")
        }.build()
        val response = chain.proceed(request)
        if (response.code == 401 && session != null && restoreToken == null) {
            scope.launch { sessions.expire(session) }
        }
        return response
    }
}
