package com.kkulevel.common.config

import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.module.kotlin.KotlinModule
import com.kkulevel.common.auth.LoginUser
import io.swagger.v3.core.jackson.ModelResolver
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springdoc.core.providers.ObjectMapperProvider
import org.springdoc.core.utils.SpringDocUtils
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * API 문서: `/swagger-ui.html` (JSON은 `/v3/api-docs`).
 * Swagger UI의 Authorize 버튼에 액세스 토큰을 넣으면 인증이 필요한 API도 호출할 수 있어요.
 */
@Configuration
@ConditionalOnProperty(prefix = "springdoc.api-docs", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class OpenApiConfig {
    init {
        // @LoginUser 파라미터는 토큰에서 채우므로 문서의 요청 파라미터에 보이지 않게 해요
        SpringDocUtils.getConfig().addAnnotationsToIgnore(LoginUser::class.java)
    }

    @Bean
    fun snakeCaseModelResolver(provider: ObjectMapperProvider): ModelResolver =
        // 실제 응답은 Jackson 3의 application.yml 설정을 써요. naming strategy를 바꾸면 두 곳을 같이 맞춰요.
        // 복사본에만 적용해서 Swagger 문서 자체의 operationId, $ref 같은 이름은 바꾸지 않아요.
        ModelResolver(
            provider
                .jsonMapper()
                .copy()
                .registerModule(KotlinModule.Builder().build())
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE),
        ).openapi31(provider.isOpenapi31)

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
