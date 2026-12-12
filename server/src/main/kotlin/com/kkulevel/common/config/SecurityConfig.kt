package com.kkulevel.common.config

import com.kkulevel.common.auth.AbsoluteSessionTimeoutFilter
import com.kkulevel.common.auth.ApiAccessDeniedHandler
import com.kkulevel.common.auth.ApiAuthenticationEntryPoint
import com.kkulevel.common.auth.LoginRateLimitFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.context.SecurityContextHolderFilter
import org.springframework.security.web.savedrequest.NullRequestCache
import tools.jackson.databind.ObjectMapper

/**
 * 아래 [PUBLIC_PATHS]를 뺀 모든 경로는 `Authorization: Bearer <access_token>`이 필요해요.
 * `access_token`은 로그인할 때 받은 세션 ID예요 (Spring Session JDBC, common/auth/BearerSessionIdResolver).
 * 새 API는 따로 설정하지 않아도 인증이 걸려요.
 */
@Configuration
class SecurityConfig(
    private val authenticationEntryPoint: ApiAuthenticationEntryPoint,
    private val accessDeniedHandler: ApiAccessDeniedHandler,
    private val properties: KkulevelProperties,
    private val objectMapper: ObjectMapper,
) {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            // 쿠키를 쓰지 않고 Authorization 헤더로만 인증해요. 브라우저가 쿠키를 자동으로 싣는 CSRF 공격이 통하지 않아서 꺼요
            csrf { disable() }
            httpBasic { disable() }
            formLogin { disable() }
            logout { disable() }
            // 세션은 로그인 API(SessionTokenService)만 만들어요. 인증이 안 된 요청은 세션을 만들지 않아요
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.NEVER }
            requestCache { requestCache = NullRequestCache() }
            // 로그인·회원가입과 이메일·비밀번호 변경은 IP마다 1분에 정해진 횟수까지만 받아요 (넘으면 429). 세션을 보기 전에 먼저 막아요
            addFilterBefore<SecurityContextHolderFilter>(LoginRateLimitFilter(properties.rateLimit, objectMapper))
            addFilterBefore<SecurityContextHolderFilter>(AbsoluteSessionTimeoutFilter(properties.session.absoluteTimeout))
            authorizeHttpRequests {
                PUBLIC_PATHS.forEach { authorize(it, permitAll) }
                authorize(anyRequest, authenticated)
            }
            exceptionHandling {
                authenticationEntryPoint = this@SecurityConfig.authenticationEntryPoint
                accessDeniedHandler = this@SecurityConfig.accessDeniedHandler
            }
        }
        return http.build()
    }

    companion object {
        /** 토큰 없이 부를 수 있는 경로 */
        val PUBLIC_PATHS =
            listOf(
                // 이메일 로그인·회원가입과 소셜 로그인만 열어요. 로그아웃 등 나머지 auth API는 인증이 필요해요
                "/auth/login",
                "/auth/signup",
                "/auth/oauth/**",
                "/actuator/health",
                "/swagger-ui.html",
                "/swagger-ui/**",
                "/v3/api-docs/**",
                // 에러 응답(ApiErrorController)을 401로 덮어쓰지 않게 열어 둬요
                "/error",
            )
    }
}
