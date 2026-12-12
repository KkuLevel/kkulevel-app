package com.kkulevel.photo.controller

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.photo.TestImages
import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.patch
import tools.jackson.databind.ObjectMapper
import java.nio.file.Files
import java.nio.file.Path

@IntegrationTest
class PhotoControllerTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired properties: KkulevelProperties,
) {
    private val photoDir: Path = Path.of(properties.photo.dir)

    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM level_photos")
        photoDir.toFile().deleteRecursively()
    }

    @Test
    fun `사진을 올리면 201과 빈 칸 번호, 파일 URL을 돌려주고 원본과 썸네일을 저장한다`() {
        upload(level = 3).andExpect {
            status { isCreated() }
            jsonPath("$.level") { value(3) }
            jsonPath("$.slot") { value(1) }
            jsonPath("$.image_url") { value(org.hamcrest.Matchers.matchesPattern("/photos/\\d+/image\\?v=\\d+")) }
            jsonPath("$.thumb_url") { value(org.hamcrest.Matchers.matchesPattern("/photos/\\d+/thumb\\?v=\\d+")) }
            jsonPath("$.created_at") { exists() }
        }

        val id = onlyPhotoId()
        assertThat(Files.isRegularFile(photoDir.resolve("$USER/$id.jpg"))).isTrue()
        assertThat(Files.isRegularFile(photoDir.resolve("$USER/${id}_thumb.jpg"))).isTrue()
    }

    @Test
    fun `한 레벨에 4번째 사진을 올리면 409 PHOTO_SLOT_FULL을 돌려준다`() {
        repeat(3) { upload(level = 2).andExpect { status { isCreated() } } }

        upload(level = 2).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("PHOTO_SLOT_FULL") }
        }
        // 다른 레벨은 영향이 없어요
        upload(level = 3).andExpect { status { isCreated() } }
    }

    @Test
    fun `이미 찬 칸을 골라서 올리면 409 PHOTO_SLOT_TAKEN을 돌려준다`() {
        upload(level = 1, slot = 2).andExpect { status { isCreated() } }

        upload(level = 1, slot = 2).andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("PHOTO_SLOT_TAKEN") }
        }
    }

    @Test
    fun `범위 밖 레벨이나 이미지가 아닌 파일은 400을 돌려준다`() {
        upload(level = 6).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_REQUEST") }
        }
        upload(level = 1, bytes = "hello".toByteArray()).andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("PHOTO_INVALID_FILE") }
        }
    }

    @Test
    fun `목록은 내 사진만 레벨과 칸 순서로 돌려주고 level로 거를 수 있다`() {
        upload(level = 4)
        upload(level = 1)
        upload(level = 1)
        upload(level = 1, userId = OTHER_USER)

        mockMvc
            .get("/photos") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect {
                status { isOk() }
                jsonPath("$.items.length()") { value(3) }
                jsonPath("$.items[0].level") { value(1) }
                jsonPath("$.items[0].slot") { value(1) }
                jsonPath("$.items[1].slot") { value(2) }
                jsonPath("$.items[2].level") { value(4) }
            }

        mockMvc
            .get("/photos?level=1") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect { jsonPath("$.items.length()") { value(2) } }
    }

    @Test
    fun `사진 파일은 본인만 받을 수 있다`() {
        val thumbUrl = field(upload(level = 1), "thumb_url")

        mockMvc
            .get(thumbUrl) { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect {
                status { isOk() }
                content { contentType(MediaType.IMAGE_JPEG) }
            }
        mockMvc
            .get(thumbUrl) { header("Authorization", TestTokens.bearer(OTHER_USER)) }
            .andExpect {
                status { isForbidden() }
                jsonPath("$.error.code") { value("PHOTO_FORBIDDEN") }
            }
        mockMvc.get(thumbUrl).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `사진을 다른 레벨로 옮기면 그 레벨의 빈 칸에 들어가고, 찬 칸으로는 옮길 수 없다`() {
        val id = field(upload(level = 1), "id")
        upload(level = 5, slot = 1)

        patch(id, """{"level": 5}""").andExpect {
            status { isOk() }
            jsonPath("$.level") { value(5) }
            jsonPath("$.slot") { value(2) }
        }
        patch(id, """{"slot": 1}""").andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("PHOTO_SLOT_TAKEN") }
        }
        patch(id, """{}""").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `사진을 교체하면 URL의 버전이 바뀐다`() {
        val response = upload(level = 1)
        val id = field(response, "id")
        val before = field(response, "image_url")

        val after =
            field(
                mockMvc
                    .multipart(HttpMethod.PUT, "/photos/$id/file") {
                        file(MockMultipartFile("file", "b.jpg", "image/jpeg", TestImages.jpeg(300, 300)))
                        header("Authorization", TestTokens.bearer(USER))
                    }.andExpect { status { isOk() } },
                "image_url",
            )

        assertThat(after).startsWith("/photos/$id/image?v=").isNotEqualTo(before)
    }

    @Test
    fun `사진을 지우면 204를 돌려주고 파일도 지운다`() {
        val id = field(upload(level = 1), "id")

        mockMvc
            .delete("/photos/$id") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect { status { isNoContent() } }

        assertThat(Files.exists(photoDir.resolve("$USER/$id.jpg"))).isFalse()
        assertThat(Files.exists(photoDir.resolve("$USER/${id}_thumb.jpg"))).isFalse()
        mockMvc
            .delete("/photos/$id") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect { jsonPath("$.error.code") { value("PHOTO_NOT_FOUND") } }
    }

    @Test
    fun `커밋 뒤 파일 하나를 못 지워도 204이고 나머지 파일은 지운다`() {
        val id = field(upload(level = 1), "id")
        // 원본 자리를 비어 있지 않은 폴더로 바꿔서 PhotoStorage.delete가 예외를 던지게 해요
        val image = photoDir.resolve("$USER/$id.jpg")
        Files.delete(image)
        Files.createDirectories(image)
        Files.writeString(image.resolve("keep.txt"), "x")

        mockMvc
            .delete("/photos/$id") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect { status { isNoContent() } }

        assertThat(Files.exists(photoDir.resolve("$USER/${id}_thumb.jpg"))).isFalse()
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM level_photos WHERE id = ?", Long::class.java, id.toLong())).isZero()
    }

    @Test
    fun `남의 사진은 옮기거나 지울 수 없다`() {
        val id = field(upload(level = 1, userId = OTHER_USER), "id")

        patch(id, """{"level": 2}""").andExpect { status { isForbidden() } }
        mockMvc
            .delete("/photos/$id") { header("Authorization", TestTokens.bearer(USER)) }
            .andExpect { status { isForbidden() } }
    }

    private fun upload(
        level: Int,
        slot: Int? = null,
        userId: Long = USER,
        bytes: ByteArray = TestImages.jpeg(800, 600),
    ): ResultActionsDsl =
        mockMvc.multipart("/photos") {
            file(MockMultipartFile("file", "a.jpg", "image/jpeg", bytes))
            param("level", level.toString())
            slot?.let { param("slot", it.toString()) }
            header("Authorization", TestTokens.bearer(userId))
        }

    private fun patch(
        id: String,
        body: String,
    ): ResultActionsDsl =
        mockMvc.patch("/photos/$id") {
            contentType = MediaType.APPLICATION_JSON
            content = body
            header("Authorization", TestTokens.bearer(USER))
        }

    private fun field(
        result: ResultActionsDsl,
        name: String,
    ): String =
        objectMapper
            .readTree(result.andReturn().response.contentAsString)
            .get(name)
            .asString()

    private fun onlyPhotoId(): Long = jdbcTemplate.queryForObject("SELECT id FROM level_photos", Long::class.java) ?: 0

    companion object {
        private const val USER = 1L
        private const val OTHER_USER = 2L
    }
}
