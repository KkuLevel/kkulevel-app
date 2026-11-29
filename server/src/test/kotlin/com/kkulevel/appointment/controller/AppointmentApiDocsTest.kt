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
        for (name in NULLABLE_FIELDS.keys) {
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
        for ((name, nullable) in NULLABLE_FIELDS) {
            for ((property, value) in properties(schema(document, name))) {
                val type = (value as Map<*, *>)["type"]
                val allowsNull = type is List<*> && "null" in type
                assertThat(allowsNull).describedAs("$name.$property").isEqualTo(property in nullable)
            }
        }
    }

    @Test
    fun `약속 만들기와 참여 설명에 SCALE_REQUIRED가 있다`() {
        val paths = apiDocs()["paths"] as Map<*, *>
        for (path in listOf("/appointments", "/appointments/join")) {
            val post = (paths[path] as Map<*, *>)["post"] as Map<*, *>
            assertThat(post["description"] as String).describedAs(path).contains("SCALE_REQUIRED")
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

    private fun schema(
        document: Map<*, *>,
        name: String,
    ): Map<*, *> {
        val schemas = (document["components"] as Map<*, *>)["schemas"] as Map<*, *>
        return schemas[name] as Map<*, *>
    }

    private fun properties(schema: Map<*, *>): Map<*, *> = schema["properties"] as Map<*, *>

    companion object {
        /** 약속 API의 요청·응답 스키마와 그중 null이 올 수 있는 필드 */
        private val NULLABLE_FIELDS =
            mapOf(
                "CreateAppointmentRequest" to setOf("place"),
                "UpdateAppointmentRequest" to setOf("place"),
                "JoinAppointmentRequest" to emptySet(),
                "SubmitLevelRequest" to emptySet(),
                "AppointmentResponse" to setOf("place", "my_level"),
                "ParticipantResponse" to emptySet(),
                "AppointmentSummaryResponse" to setOf("place"),
                "InvitePreviewResponse" to setOf("place", "my_status"),
                "AppointmentResultResponse" to setOf("result_level"),
            )
    }
}
