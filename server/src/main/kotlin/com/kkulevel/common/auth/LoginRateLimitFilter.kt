package com.kkulevel.common.auth

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.common.error.ErrorResponse
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.Bucket
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.OrRequestMatcher
import org.springframework.security.web.util.matcher.RequestMatcher
import org.springframework.web.filter.OncePerRequestFilter
import tools.jackson.databind.ObjectMapper
import java.time.Duration
import java.util.Collections
import java.util.concurrent.TimeUnit

/**
 * 로그인·회원가입 API(인증 없이 열린 경로)와 지금 비밀번호를 받는 이메일·비밀번호 변경 API를
 * IP마다 합쳐서 1분에 [KkulevelProperties.RateLimit.loginPerMinute]번까지만 받아요.
 * 넘으면 429 `RATE_LIMITED`와 `Retry-After`(초)를 돌려줘요. 비밀번호 대입과 계정 생성 남용을 늦추려고요 (CLAUDE.md §6).
 *
 * - 서블릿 필터로 한 번, 보안 체인에서 한 번 두 번 돌지 않게 `@Component`로 등록하지 않고 [com.kkulevel.common.config.SecurityConfig]에서만 넣어요.
 * - 클라이언트 IP는 `request.remoteAddr`예요. 배포 서버는 프록시(Caddy) 뒤라 `server.forward-headers-strategy: native`로
 *   프록시가 넣은 `X-Forwarded-For`의 실제 IP가 들어와요 (application-prod.yml).
 * - 기록은 서버 메모리에만 둬요 (서버 1대). 오래 안 쓴 IP부터 지워서 [KkulevelProperties.RateLimit.maxClients]개를 넘지 않아요.
 */
class LoginRateLimitFilter(
    private val limit: KkulevelProperties.RateLimit,
    private val objectMapper: ObjectMapper,
) : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(javaClass)

    private val buckets: MutableMap<String, Bucket> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, Bucket>(INITIAL_CAPACITY, LOAD_FACTOR, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bucket>): Boolean = size > limit.maxClients
            },
        )

    // MVC와 같은 PathPattern으로 디코딩한 경로를 봐요. requestURI를 그대로 비교하면 /auth/logi%6e처럼 인코딩해 비켜 갈 수 있어요
    override fun shouldNotFilter(request: HttpServletRequest): Boolean = !LIMITED_REQUESTS.matches(request)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val bucket = buckets.computeIfAbsent(request.remoteAddr) { newBucket() }
        val probe = bucket.tryConsumeAndReturnRemaining(1)
        if (probe.isConsumed) {
            filterChain.doFilter(request, response)
            return
        }
        // IP는 개인정보라 로그에 남기지 않아요. 몇 번 막혔는지는 proxy 접근 로그로 봐요
        log.warn("login rate limit exceeded on {}", request.requestURI)
        val retryAfterSeconds = TimeUnit.NANOSECONDS.toSeconds(probe.nanosToWaitForRefill).coerceAtLeast(1)
        response.setHeader(HttpHeaders.RETRY_AFTER, retryAfterSeconds.toString())
        response.status = ErrorCode.RATE_LIMITED.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        objectMapper.writeValue(response.outputStream, ErrorResponse.of(ErrorCode.RATE_LIMITED))
    }

    private fun newBucket(): Bucket =
        Bucket
            .builder()
            .addLimit(
                Bandwidth
                    .builder()
                    .capacity(limit.loginPerMinute)
                    .refillGreedy(limit.loginPerMinute, Duration.ofMinutes(1))
                    .build(),
            ).build()

    private companion object {
        const val INITIAL_CAPACITY = 256
        const val LOAD_FACTOR = 0.75f

        val LIMITED_REQUESTS: RequestMatcher =
            PathPatternRequestMatcher.withDefaults().let { paths ->
                OrRequestMatcher(
                    paths.matcher(HttpMethod.POST, "/auth/login"),
                    paths.matcher(HttpMethod.POST, "/auth/signup"),
                    paths.matcher(HttpMethod.POST, "/auth/oauth/**"),
                    // 로그인한 사용자도 세션을 빼앗기면 지금 비밀번호를 대입할 수 있어서 같이 막아요
                    paths.matcher(HttpMethod.PUT, "/users/me/email"),
                    paths.matcher(HttpMethod.PUT, "/users/me/password"),
                )
            }
    }
}
