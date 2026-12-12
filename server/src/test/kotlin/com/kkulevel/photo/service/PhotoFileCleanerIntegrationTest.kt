package com.kkulevel.photo.service

import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.photo.TestImages
import com.kkulevel.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Instant

/** 실제 DB의 `users`·`level_photos`로 정리해도 올린 사진은 남고 탈퇴한 사용자의 폴더만 지워지는지 확인해요. */
@IntegrationTest
class PhotoFileCleanerIntegrationTest(
    @Autowired private val photoService: PhotoService,
    @Autowired private val cleaner: PhotoFileCleaner,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired properties: KkulevelProperties,
) {
    private val photoDir: Path = Path.of(properties.photo.dir)
    private var withdrawn = 0L

    @AfterEach
    fun cleanUp() {
        jdbcTemplate.update("DELETE FROM level_photos WHERE user_id = ?", ACTIVE)
        for (userId in listOf(ACTIVE, withdrawn, MISSING)) photoDir.resolve("$userId").toFile().deleteRecursively()
    }

    @Test
    fun `PhotoService로 올린 사진은 오래돼도 남고 탈퇴한 사용자 폴더만 지운다`() {
        val photo = photoService.create(ACTIVE, level = 2, slot = null, file = TestImages.jpeg(400, 300))
        val id = checkNotNull(jdbcTemplate.queryForObject("SELECT id FROM level_photos WHERE user_id = ?", Long::class.java, ACTIVE))
        val uploaded = listOf(photoDir.resolve("$ACTIVE/$id.jpg"), photoDir.resolve("$ACTIVE/${id}_thumb.jpg"))
        // 행이 있는 파일은 오래돼도 남아야 해요
        uploaded.forEach { Files.setLastModifiedTime(it, FileTime.from(Instant.parse("2020-01-01T00:00:00Z"))) }
        withdrawn = newWithdrawnUser()
        Files.createDirectories(photoDir.resolve("$withdrawn"))
        Files.writeString(photoDir.resolve("$withdrawn/1.jpg"), "old")
        Files.createDirectories(photoDir.resolve("$MISSING"))
        Files.writeString(photoDir.resolve("$MISSING/1.jpg"), "unknown")

        val result = cleaner.clean()

        assertThat(photo.level).isEqualTo(2)
        uploaded.forEach { assertThat(it).isRegularFile() }
        assertThat(photoDir.resolve("$withdrawn")).doesNotExist()
        assertThat(photoDir.resolve("$MISSING/1.jpg")).exists()
        assertThat(result.deletedUserDirs).isGreaterThanOrEqualTo(1)
        assertThat(result.unknownUserDirs).isGreaterThanOrEqualTo(1)
    }

    private fun newWithdrawnUser(): Long =
        checkNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO users (login_type, nickname, created_at, deleted_at) VALUES ('kakao', '떠난사람', now(), now()) RETURNING id",
                Long::class.java,
            ),
        )

    private companion object {
        const val ACTIVE = 94L
        const val MISSING = 999_999_999L
    }
}
