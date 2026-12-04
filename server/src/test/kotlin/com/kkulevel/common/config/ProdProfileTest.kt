package com.kkulevel.common.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.env.CompositePropertySource
import org.springframework.core.io.ClassPathResource

/**
 * VM에서 쓰는 prod 프로필 설정이 보안 기준대로인지 봐요 (API 문서는 local에서만 #136, actuator는 health만, 프록시 뒤 IP).
 * 앱을 prod로 띄우지 않고 설정 파일만 읽어요. prod 값이 기본값(application.yml)을 덮어써요.
 */
class ProdProfileTest {
    private val settings: CompositePropertySource =
        CompositePropertySource("prod").apply {
            // 먼저 넣은 쪽이 이겨요: prod → 기본
            listOf("application-prod.yml", "application.yml").forEach { file ->
                YamlPropertySourceLoader().load(file, ClassPathResource(file)).forEach(::addPropertySource)
            }
        }

    private fun value(key: String): String? = settings.getProperty(key)?.toString()

    @Test
    fun `prod에서는 API 문서와 Swagger UI를 끈다`() {
        assertThat(value("springdoc.api-docs.enabled")).isEqualTo("false")
        assertThat(value("springdoc.swagger-ui.enabled")).isEqualTo("false")
    }

    @Test
    fun `prod에서도 actuator는 health만 열고 상세 정보는 숨긴다`() {
        assertThat(value("management.endpoints.web.exposure.include")).isEqualTo("health")
        assertThat(value("management.endpoint.health.show-details")).isEqualTo("never")
    }

    @Test
    fun `prod는 프록시가 넣은 클라이언트 IP를 써서 요청 횟수 제한이 IP마다 센다`() {
        assertThat(value("server.forward-headers-strategy")).isEqualTo("native")
    }
}
