package com.kkulevel.common.config

import com.kkulevel.common.auth.LoginUser
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.utils.SpringDocUtils
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * API 문서: `/swagger-ui.html` (JSON은 `/v3/api-docs`).
 * Swagger UI의 Authorize 버튼에 액세스 토큰을 넣으면 인증이 필요한 API도 호출할 수 있어요.
 */
@Configuration
class OpenApiConfig {
    init {
        // @LoginUser 파라미터는 토큰에서 채우므로 문서의 요청 파라미터에 보이지 않게 해요
        SpringDocUtils.getConfig().addAnnotationsToIgnore(LoginUser::class.java)
    }

    @Bean
    fun openApi(): OpenAPI =
        OpenAPI()
            .info(Info().title("꾸레벨 API").version("v1"))
            .components(
                Components().addSecuritySchemes(
                    BEARER_AUTH,
                    SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .description("로그인 응답의 access_token (세션 ID)"),
                ),
            ).addSecurityItem(SecurityRequirement().addList(BEARER_AUTH))

    companion object {
        private const val BEARER_AUTH = "bearerAuth"
    }
}
