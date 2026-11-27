package com.kkulevel.auth.controller

import com.kkulevel.auth.dto.AuthResponse
import com.kkulevel.auth.dto.LoginRequest
import com.kkulevel.auth.dto.OAuthLoginRequest
import com.kkulevel.auth.dto.SignupRequest
import com.kkulevel.auth.service.AuthService
import com.kkulevel.common.auth.LoginUser
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 로그인·가입·로그아웃 (01-A, 01-B). 로그아웃만 인증이 필요해요 (SecurityConfig.PUBLIC_PATHS). */
@RestController
@RequestMapping("/auth")
class AuthController(
    private val authService: AuthService,
) {
    @PostMapping("/oauth/{provider}")
    fun oauthLogin(
        @PathVariable provider: String,
        @Valid @RequestBody request: OAuthLoginRequest,
    ): AuthResponse = authService.loginWithOAuth(provider, request.idToken, request.nonce)

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(
        @Valid @RequestBody request: SignupRequest,
    ): AuthResponse = authService.signup(request)

    @PostMapping("/login")
    fun login(
        @Valid @RequestBody request: LoginRequest,
    ): AuthResponse = authService.login(request)

    /** 지금 세션만 지워요. 다른 기기의 세션은 그대로예요. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(
        @Suppress("UNUSED_PARAMETER") @LoginUser userId: Long,
        request: HttpServletRequest,
    ) {
        request.getSession(false)?.invalidate()
    }
}
