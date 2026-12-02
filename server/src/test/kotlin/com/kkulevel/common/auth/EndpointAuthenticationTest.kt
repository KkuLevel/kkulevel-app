package com.kkulevel.common.auth

import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.authority.AuthorityUtils
import org.springframework.security.web.access.WebInvocationPrivilegeEvaluator
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping

/**
 * 컨트롤러에 있는 모든 API를 돌면서, 열어 둔 것 말고는 모두 로그인이 필요한지 봐요 (서버 컨벤션 §5, auth-contract §2.1).
 * 새 API를 만들면 따로 테스트를 쓰지 않아도 여기서 같이 확인돼요.
 */
@IntegrationTest
class EndpointAuthenticationTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired @Qualifier("requestMappingHandlerMapping") private val handlerMapping: RequestMappingHandlerMapping,
    @Autowired private val privilegeEvaluator: WebInvocationPrivilegeEvaluator,
) {
    private val anonymous =
        AnonymousAuthenticationToken("test", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"))

    /** 등록된 모든 API의 (메서드, 경로). 메서드를 정하지 않은 매핑은 GET으로 봐요. */
    private fun endpoints(): List<Endpoint> =
        handlerMapping.handlerMethods.keys.flatMap { info ->
            val methods = info.methodsCondition.methods.ifEmpty { setOf(RequestMethod.GET) }
            info.patternValues.flatMap { pattern -> methods.map { Endpoint(HttpMethod.valueOf(it.name), pattern) } }
        }

    @Test
    fun `열어 둔 API 말고는 토큰 없이 부르면 모두 401이다`() {
        val protectedEndpoints = endpoints().filterNot { it.isPublic() }
        // 컨트롤러를 못 찾아서 아무것도 확인하지 않고 통과하는 일이 없게 해요
        assertThat(protectedEndpoints.map { it.pattern }).contains("/users/me", "/auth/logout", "/appointments")

        val notProtected =
            protectedEndpoints.mapNotNull { endpoint ->
                val path = endpoint.pattern.replace(PATH_VARIABLE, "1")
                // 보안 설정(SecurityConfig)이 막는지 따로 봐요. 컨트롤러의 @LoginUser만 401을 내고 있어도 잡으려고요
                val allowedBySecurity = privilegeEvaluator.isAllowed("", path, endpoint.method.name(), anonymous)
                val status =
                    mockMvc
                        .perform(MockMvcRequestBuilders.request(endpoint.method, path))
                        .andReturn()
                        .response.status
                "${endpoint.method} ${endpoint.pattern} → $status, 보안 설정 통과=$allowedBySecurity"
                    .takeIf { allowedBySecurity || status != 401 }
            }
        assertThat(notProtected).describedAs("토큰 없이 열리는 API").isEmpty()
    }

    @Test
    fun `토큰 없이 여는 API는 로그인과 가입뿐이다`() {
        val publicApis = endpoints().filter { "${it.method} ${it.pattern}" in PUBLIC_APIS }.map { "${it.method} ${it.pattern}" }

        assertThat(publicApis).containsExactlyInAnyOrderElementsOf(PUBLIC_APIS)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/actuator/env", "/actuator/heapdump", "/actuator/threaddump", "/actuator/beans",
            "/actuator/configprops", "/actuator/mappings", "/actuator/loggers", "/actuator/metrics",
        ],
    )
    fun `로그인해도 actuator는 health 말고 열리지 않는다`(path: String) {
        mockMvc.get(path) { header("Authorization", TestTokens.bearer()) }.andExpect { status { isNotFound() } }
    }

    private data class Endpoint(
        val method: HttpMethod,
        val pattern: String,
    ) {
        // 에러 응답과 API 문서는 Spring·springdoc이 만든 경로예요. API 문서는 prod에서 꺼요 (ProdProfileTest)
        fun isPublic(): Boolean =
            "$method $pattern" in PUBLIC_APIS ||
                pattern == "/error" ||
                pattern.startsWith("/v3/api-docs") ||
                pattern.startsWith("/swagger-ui")
    }

    companion object {
        /** 토큰 없이 여는 API (SecurityConfig.PUBLIC_PATHS, auth-contract §2.1). 늘리려면 여기와 두 곳을 같이 고쳐요 */
        private val PUBLIC_APIS = setOf("POST /auth/login", "POST /auth/signup", "POST /auth/oauth/{provider}")

        private val PATH_VARIABLE = Regex("\\{[^}]+}")
    }
}
