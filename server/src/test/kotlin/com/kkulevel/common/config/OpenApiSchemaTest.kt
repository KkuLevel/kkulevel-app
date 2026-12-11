package com.kkulevel.common.config

import com.kkulevel.appointment.domain.AppointmentStatus
import com.kkulevel.appointment.domain.ParticipantStatus
import com.kkulevel.appointment.dto.ParticipantResponse
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import tools.jackson.databind.ObjectMapper

@IntegrationTest
class OpenApiSchemaTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val objectMapper: ObjectMapper,
) {
    @Test
    fun `모든 스키마의 프로퍼티는 snake_case이고 OpenAPI 문서의 키는 유지한다`() {
        for ((name, schema) in schemas()) {
            val properties = (schema as Map<*, *>)["properties"] as? Map<*, *> ?: continue
            for (property in properties.keys) {
                assertThat(property as String).describedAs("$name.$property").matches("[a-z][a-z0-9]*(?:_[a-z0-9]+)*")
            }
        }
        mockMvc.get("/v3/api-docs").andExpect {
            jsonPath("$.paths['/appointments'].post.operationId") { exists() }
            jsonPath("$.paths['/appointments'].post.requestBody") { exists() }
            jsonPath("$.paths['/appointments'].post.operation_id") { doesNotExist() }
        }
    }

    @Test
    fun `OpenAPI 3_1의 숫자와 배열 타입 정보를 유지한다`() {
        val schemas = schemas()
        val appointment = schemas["AppointmentResponse"] as Map<*, *>
        val properties = appointment["properties"] as Map<*, *>
        assertThat((properties["id"] as Map<*, *>)["type"]).isEqualTo("integer")
        assertThat((properties["participants"] as Map<*, *>)["type"]).isEqualTo("array")
        assertThat((properties["starts_at"] as Map<*, *>)["type"]).isEqualTo("string")
        assertThat((properties["starts_at"] as Map<*, *>)["format"]).isEqualTo("date-time")
    }

    @Test
    fun `약속 요청과 응답 스키마의 필드 이름은 실제 JSON과 같은 snake_case다`() {
        val schemas = schemas()
        assertFields(schemas, "CreateAppointmentRequest", "title", "starts_at", "place")
        assertFields(schemas, "UpdateAppointmentRequest", "title", "starts_at", "place")
        assertFields(schemas, "JoinAppointmentRequest", "invite_code")
        assertFields(
            schemas,
            "AppointmentResponse",
            "id",
            "title",
            "starts_at",
            "place",
            "status",
            "invite_code",
            "created_by_me",
            "my_level",
            "submitted_count",
            "participant_count",
            "participants",
        )
        assertFields(
            schemas,
            "LevelPhotoResponse",
            "id",
            "level",
            "slot",
            "image_url",
            "thumb_url",
            "created_at",
        )
    }

    @Test
    fun `참여자 Boolean 필드 이름도 실제 직렬화와 같다`() {
        val json = objectMapper.readValue(objectMapper.writeValueAsString(ParticipantResponse(true, false, true, "민지")), Map::class.java)
        val schema = schemas()["ParticipantResponse"] as Map<*, *>
        val properties = schema["properties"] as Map<*, *>

        assertThat(properties.keys).containsExactlyInAnyOrderElementsOf(json.keys)
    }

    @Test
    fun `상태 enum은 실제 JsonValue와 같은 소문자 값이다`() {
        val schemas = schemas()
        val appointment = schemas["AppointmentResponse"] as Map<*, *>
        val properties = appointment["properties"] as Map<*, *>
        val status = properties["status"] as Map<*, *>
        assertThat(status["enum"] as List<*>).containsExactlyInAnyOrderElementsOf(AppointmentStatus.entries.map { it.value })
        val preview = schemas["InvitePreviewResponse"] as Map<*, *>
        val previewProperties = preview["properties"] as Map<*, *>
        val myStatus = previewProperties["my_status"] as Map<*, *>
        assertThat(myStatus["enum"] as List<*>).containsExactlyInAnyOrderElementsOf(ParticipantStatus.entries.map { it.value })
    }

    @Test
    fun `목록과 에러 응답의 감싸는 구조를 유지한다`() {
        val schemas = schemas()
        val items = schemas["ItemsResponseAppointmentSummaryResponse"] as Map<*, *>
        val properties = items["properties"] as Map<*, *>
        assertThat(properties.keys).containsExactly("items")
        val array = properties["items"] as Map<*, *>
        val element = array["items"] as Map<*, *>
        assertThat(element["\$ref"]).isEqualTo("#/components/schemas/AppointmentSummaryResponse")
        assertFields(schemas, "ErrorResponse", "error")
        val error = schemas["ErrorResponse"] as Map<*, *>
        val errorProperties = error["properties"] as Map<*, *>
        val body = errorProperties["error"] as Map<*, *>
        val ref = body["\$ref"] as String
        assertFields(schemas, ref.substringAfterLast('/'), "code", "message")
    }

    private fun assertFields(
        schemas: Map<*, *>,
        name: String,
        vararg expected: String,
    ) {
        val schema = schemas[name] as Map<*, *>
        val properties = schema["properties"] as Map<*, *>
        assertThat(properties.keys).describedAs(name).containsExactlyInAnyOrder(*expected)
    }

    private fun schemas(): Map<*, *> {
        val response =
            mockMvc
                .get("/v3/api-docs")
                .andExpect { status { isOk() } }
                .andReturn()
                .response
        val document = objectMapper.readValue(response.contentAsString, Map::class.java)
        val components = document["components"] as Map<*, *>
        return components["schemas"] as Map<*, *>
    }
}
