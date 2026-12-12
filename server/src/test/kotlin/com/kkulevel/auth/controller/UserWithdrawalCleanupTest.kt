package com.kkulevel.auth.controller

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.photo.TestImages
import com.kkulevel.support.IntegrationTest
import com.kkulevel.support.TestTokens
import com.kkulevel.support.TestWithdrawalFailures
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

/**
 * 탈퇴 이벤트(`UserWithdrawnEvent`)를 받은 notify·photo가 그 사용자의 행과 파일을 지우는지 확인해요. friend는 FriendControllerTest에 있어요.
 * 친구 요청 API로 만든 알림이 지워지는 것도 FriendControllerTest에 있어요.
 */
@IntegrationTest
class UserWithdrawalCleanupTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired properties: KkulevelProperties,
) {
    private val photoDir: Path = Path.of(properties.photo.dir)

    @AfterEach
    fun cleanUp() {
        TestWithdrawalFailures.failFor.clear()
        jdbcTemplate.update("DELETE FROM device_tokens WHERE token LIKE 'withdraw-test-%'")
        jdbcTemplate.update("DELETE FROM notification_settings WHERE user_id = ?", OTHER)
        jdbcTemplate.update("DELETE FROM notifications WHERE user_id = ? OR actor_user_id = ?", OTHER, OTHER)
        jdbcTemplate.update("DELETE FROM level_photos WHERE user_id = ?", OTHER)
        photoDir.resolve("$OTHER").toFile().deleteRecursively()
    }

    @Test
    fun `탈퇴하면 기기 토큰, 알림 설정, 레벨 사진의 행과 파일이 지워지고 다른 사람 것은 남는다`() {
        val leaver = newUser()
        for (user in listOf(leaver, OTHER)) {
            registerDevice(user, "withdraw-test-$user")
            mockMvc
                .patch("/users/me/notification-settings") {
                    header("Authorization", TestTokens.bearer(user))
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"result": false}"""
                }.andExpect { status { isOk() } }
            uploadPhoto(user)
        }
        val leaverPhotoId = photoIdOf(leaver)
        assertThat(Files.isRegularFile(photoDir.resolve("$leaver/$leaverPhotoId.jpg"))).isTrue()
        friendRequestNotification(to = OTHER, from = leaver)
        friendRequestNotification(to = leaver, from = OTHER)

        mockMvc.delete("/users/me") { header("Authorization", TestTokens.bearer(leaver)) }.andExpect { status { isNoContent() } }

        assertThat(count("device_tokens", leaver)).isZero()
        assertThat(count("notification_settings", leaver)).isZero()
        assertThat(count("level_photos", leaver)).isZero()
        // 탈퇴한 사람이 보낸 친구 요청 알림은 지우고, 받은 알림은 남겨요
        assertThat(count("notifications", OTHER)).isZero()
        assertThat(count("notifications", leaver)).isEqualTo(1)
        assertThat(Files.exists(photoDir.resolve("$leaver/$leaverPhotoId.jpg"))).isFalse()
        assertThat(Files.exists(photoDir.resolve("$leaver/${leaverPhotoId}_thumb.jpg"))).isFalse()

        assertThat(count("device_tokens", OTHER)).isEqualTo(1)
        assertThat(count("notification_settings", OTHER)).isEqualTo(1)
        assertThat(count("level_photos", OTHER)).isEqualTo(1)
        assertThat(Files.isRegularFile(photoDir.resolve("$OTHER/${photoIdOf(OTHER)}.jpg"))).isTrue()
    }

    @Test
    fun `정리 리스너 하나가 실패하면 탈퇴가 롤백되고 세션과 다른 기능의 행도 남는다`() {
        val leaver = newUser()
        val bearer = TestTokens.bearer(leaver)
        registerDevice(leaver, "withdraw-test-$leaver")
        TestWithdrawalFailures.failFor += leaver

        mockMvc.delete("/users/me") { header("Authorization", bearer) }.andExpect {
            status { isInternalServerError() }
            jsonPath("$.error.code") { value("INTERNAL_ERROR") }
        }

        assertThat(
            jdbcTemplate.queryForObject("SELECT deleted_at IS NULL FROM users WHERE id = ?", Boolean::class.java, leaver),
        ).isTrue()
        assertThat(count("device_tokens", leaver)).isEqualTo(1)
        // 같은 토큰으로 계속 쓸 수 있어서 탈퇴를 다시 시도할 수 있다
        mockMvc.get("/users/me") { header("Authorization", bearer) }.andExpect { status { isOk() } }

        TestWithdrawalFailures.failFor.clear()
        mockMvc.delete("/users/me") { header("Authorization", bearer) }.andExpect { status { isNoContent() } }
        assertThat(count("device_tokens", leaver)).isZero()
        mockMvc.get("/users/me") { header("Authorization", bearer) }.andExpect { status { isUnauthorized() } }
    }

    private fun newUser(): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO users (login_type, provider_sub, nickname, created_at) VALUES ('kakao', ?, '떠날사람', now()) RETURNING id",
                Long::class.java,
                "withdraw-cleanup-${UUID.randomUUID()}",
            ),
        )

    private fun registerDevice(
        user: Long,
        token: String,
    ) {
        mockMvc
            .post("/devices") {
                header("Authorization", TestTokens.bearer(user))
                contentType = MediaType.APPLICATION_JSON
                content = """{"token": "$token", "platform": "android"}"""
            }.andExpect { status { is2xxSuccessful() } }
    }

    private fun uploadPhoto(user: Long) {
        mockMvc
            .multipart("/photos") {
                file(MockMultipartFile("file", "a.jpg", "image/jpeg", TestImages.jpeg(400, 300)))
                param("level", "2")
                header("Authorization", TestTokens.bearer(user))
            }.andExpect { status { isCreated() } }
    }

    private fun friendRequestNotification(
        to: Long,
        from: Long,
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO notifications (user_id, type, actor_user_id, title, body, created_at)
            VALUES (?, 'friend_request', ?, '친구 요청', '누군가 친구 요청을 보냈어요', now())
            """.trimIndent(),
            to,
            from,
        )
    }

    private fun photoIdOf(user: Long): Long =
        checkNotNull(jdbcTemplate.queryForObject("SELECT id FROM level_photos WHERE user_id = ?", Long::class.java, user))

    private fun count(
        table: String,
        user: Long,
    ): Long = checkNotNull(jdbcTemplate.queryForObject("SELECT count(*) FROM $table WHERE user_id = ?", Long::class.java, user))

    private companion object {
        const val OTHER = 96L
    }
}
