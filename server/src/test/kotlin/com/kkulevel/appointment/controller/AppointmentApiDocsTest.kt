package com.kkulevel.appointment.controller

import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.ObjectMapper

/** 약속 API 문서(`/v3/api-docs`)에 앱 담당자가 알아야 할 설명과 null 정보가 나오는지 봐요 (server/docs/conventions.md 2장 ①·②). */
@IntegrationTest
class AppointmentApiDocsTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
) {
    @Test
    fun `약속 요청·응답 스키마와 모든 필드에 설명이 있다`() {
        val document = apiDocs()
        for (name in APPOINTMENT_SCHEMAS.keys) {
            val schema = schema(document, name)
            assertThat(schema["description"] as? String).describedAs(name).isNotBlank()
            for ((property, value) in properties(schema)) {
                assertThat((value as Map<*, *>)["description"] as? String).describedAs("$name.$property").isNotBlank()
            }
        }
    }

    @Test
    fun `null이 올 수 있는 필드만 문서에도 null을 허용한다`() {
        val document = apiDocs()
        for ((name, nullable) in APPOINTMENT_SCHEMAS) {
            for ((property, value) in properties(schema(document, name))) {
                val type = (value as Map<*, *>)["type"]
                val allowsNull = type is List<*> && "null" in type
                assertThat(allowsNull).describedAs("$name.$property").isEqualTo(property in nullable)
            }
        }
    }

    @Test
    fun `약속 만들기와 참여 설명에 SCALE_REQUIRED가 있고 참여 설명에는 APPOINTMENT_NOT_COLLECTING도 있다`() {
        val operations = appointmentOperations(apiDocs())
        assertThat(operations.getValue("POST /appointments")).contains("409 SCALE_REQUIRED")
        assertThat(operations.getValue("POST /appointments/join")).contains("409 SCALE_REQUIRED", "409 APPOINTMENT_NOT_COLLECTING")
    }

    @Test
    fun `약속 API 설명에 적은 4xx에는 에러 코드가 같이 있다`() {
        // 409처럼 같은 상태 코드가 여러 뜻으로 오면 앱은 error.code로 나눠야 해서, 상태 코드만 적지 않아요
        val statusWithoutCode = Regex("""(?<!\d)4\d\d(?!\d)(?! [A-Z][A-Z_]+)""")
        val operations = appointmentOperations(apiDocs())
        assertThat(operations).isNotEmpty()
        for ((operation, description) in operations) {
            assertThat(statusWithoutCode.findAll(description).map { it.value }.toList()).describedAs(operation).isEmpty()
        }
    }

    private fun apiDocs(): Map<*, *> {
        val response =
            mockMvc
                .get("/v3/api-docs")
                .andExpect { status { isOk() } }
                .andReturn()
                .response
        return objectMapper.readValue(response.contentAsString, Map::class.java)
    }

    /** `/appointments`로 시작하는 엔드포인트마다 "메서드 경로" → 설명 */
    private fun appointmentOperations(document: Map<*, *>): Map<String, String> {
        val paths = document["paths"] as Map<*, *>
        return paths
            .filterKeys { (it as String).startsWith("/appointments") }
            .flatMap { (path, methods) ->
                (methods as Map<*, *>).map { (method, operation) ->
                    "${(method as String).uppercase()} $path" to ((operation as Map<*, *>)["description"] as? String).orEmpty()
                }
            }.toMap()
    }

    private fun schema(
        document: Map<*, *>,
        name: String,
    ): Map<*, *> {
        val schemas = (document["components"] as Map<*, *>)["schemas"] as Map<*, *>
        return schemas[name] as Map<*, *>
    }

    private fun properties(schema: Map<*, *>): Map<*, *> = schema["properties"] as Map<*, *>

    companion object {
        /** 약속 API의 요청·응답 스키마 전부(설명 검사)와, 스키마마다 null이 올 수 있는 필드(null 검사) */
        private val APPOINTMENT_SCHEMAS =
            mapOf(
                "CreateAppointmentRequest" to setOf("place"),
                "UpdateAppointmentRequest" to setOf("place"),
                "JoinAppointmentRequest" to emptySet(),
                "SubmitLevelRequest" to emptySet(),
                "AppointmentResponse" to setOf("place", "my_level"),
                "ParticipantResponse" to setOf("nickname"),
                "AppointmentSummaryResponse" to setOf("place"),
                "InvitePreviewResponse" to setOf("place", "my_status"),
                "AppointmentResultResponse" to setOf("result_level"),
            )
    }
}
