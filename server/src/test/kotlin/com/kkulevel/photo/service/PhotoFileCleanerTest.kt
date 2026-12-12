package com.kkulevel.photo.service

import com.kkulevel.auth.dto.ActiveUser
import com.kkulevel.auth.service.UserService
import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.photo.domain.LevelPhoto
import com.kkulevel.photo.domain.LevelPhotoRepository
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.anyCollection
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.scheduling.TaskScheduler
import java.io.UncheckedIOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

@ExtendWith(OutputCaptureExtension::class)
class PhotoFileCleanerTest {
    @TempDir
    lateinit var tempDir: Path

    private val root: Path by lazy { Files.createDirectories(tempDir.resolve("photos")) }
    private val outside: Path by lazy { Files.createDirectories(tempDir.resolve("outside")) }
    private val photoRepository = mock(LevelPhotoRepository::class.java)
    private val userService = mock(UserService::class.java)
    private val taskScheduler = mock(TaskScheduler::class.java)
    private val clock = Clock.fixed(NOW, ZoneOffset.UTC)

    @Test
    fun `탈퇴가 확인된 사용자의 폴더만 지우고 지운 폴더마다 userId와 파일 수를 남긴다`(output: CapturedOutput) {
        users(active = listOf(ACTIVE), withdrawn = listOf(WITHDRAWN))
        rows(ACTIVE, "$ACTIVE/1.jpg", "$ACTIVE/1_thumb.jpg")
        file("$ACTIVE/1.jpg", OLD)
        file("$ACTIVE/1_thumb.jpg", OLD)
        file("$WITHDRAWN/2.jpg", OLD)
        file("$WITHDRAWN/2_thumb.jpg", NOW)

        val result = cleaner().clean()

        assertThat(root.resolve("$WITHDRAWN")).doesNotExist()
        assertThat(root.resolve("$ACTIVE/1.jpg")).exists()
        assertThat(root.resolve("$ACTIVE/1_thumb.jpg")).exists()
        assertThat(result).isEqualTo(PhotoFileCleaner.Result(deletedUserDirs = 1, deletedFiles = 2))
        assertThat(output).contains("deleted folder of withdrawn user: userId=$WITHDRAWN, files=2")
    }

    @Test
    fun `users에 행이 없는 사용자의 폴더는 지우지 않고 WARN으로 남긴다`(output: CapturedOutput) {
        users(active = emptyList(), withdrawn = emptyList())
        file("$MISSING/3.jpg", OLD)

        val result = cleaner().clean()

        assertThat(root.resolve("$MISSING/3.jpg")).exists()
        assertThat(result).isEqualTo(PhotoFileCleaner.Result(unknownUserDirs = 1))
        assertThat(output).contains("WARN").contains("without users row: userId=$MISSING")
    }

    @Test
    fun `빈 DB처럼 탈퇴한 사용자도 활동 중인 사용자도 없으면 아무것도 지우지 않는다`() {
        users(active = emptyList(), withdrawn = emptyList())
        for (userId in listOf(ACTIVE, WITHDRAWN, MISSING)) file("$userId/1.jpg", OLD)

        val result = cleaner().clean()

        for (userId in listOf(ACTIVE, WITHDRAWN, MISSING)) assertThat(root.resolve("$userId/1.jpg")).exists()
        assertThat(result).isEqualTo(PhotoFileCleaner.Result(unknownUserDirs = 3))
    }

    @Test
    fun `활동 중인 사용자의 행 없는 파일은 지우지 않고 24시간이 지난 것만 개수와 경로를 남긴다`(output: CapturedOutput) {
        users(active = listOf(ACTIVE), withdrawn = emptyList())
        rows(ACTIVE, "$ACTIVE/1.jpg", "$ACTIVE/1_thumb.jpg")
        file("$ACTIVE/1.jpg", OLD)
        file("$ACTIVE/1_thumb.jpg", OLD)
        file("$ACTIVE/2.jpg", OLD)
        file("$ACTIVE/2_thumb.jpg", NOW.minus(PhotoFileCleaner.ORPHAN_MIN_AGE).minusSeconds(1))
        // 올리는 중인 사진: 행이 아직 커밋되지 않았지만 파일은 막 쓰였어요
        file("$ACTIVE/3.jpg", NOW.minus(Duration.ofHours(23)))

        val result = cleaner().clean()

        for (name in listOf("1.jpg", "1_thumb.jpg", "2.jpg", "2_thumb.jpg", "3.jpg")) {
            assertThat(root.resolve("$ACTIVE/$name")).exists()
        }
        assertThat(result).isEqualTo(PhotoFileCleaner.Result(orphanFiles = 2))
        assertThat(output).contains("kept 2 files without level_photos rows: userId=$ACTIVE, paths=[$ACTIVE/2.jpg, $ACTIVE/2_thumb.jpg]")
    }

    @Test
    fun `탈퇴 여부를 확인하지 못하면 아무것도 지우지 않는다`() {
        `when`(userService.findWithdrawnUserIds(anyCollection())).thenThrow(DataAccessResourceFailureException("db down"))
        file("$WITHDRAWN/2.jpg", OLD)

        assertThatThrownBy { cleaner().clean() }.isInstanceOf(DataAccessResourceFailureException::class.java)
        assertThat(root.resolve("$WITHDRAWN/2.jpg")).exists()
    }

    @Test
    fun `활동 중인 사용자를 확인하지 못해도 아무것도 지우지 않는다`() {
        `when`(userService.findWithdrawnUserIds(anyCollection())).thenReturn(setOf(WITHDRAWN))
        `when`(userService.findActiveUsers(anyCollection())).thenThrow(DataAccessResourceFailureException("db down"))
        file("$WITHDRAWN/2.jpg", OLD)

        assertThatThrownBy { cleaner().clean() }.isInstanceOf(DataAccessResourceFailureException::class.java)
        assertThat(root.resolve("$WITHDRAWN/2.jpg")).exists()
    }

    @Test
    fun `한 폴더를 지우다 실패해도 나머지 폴더는 계속 정리한다`() {
        val storage = mock(PhotoStorage::class.java)
        `when`(storage.listUserIds()).thenReturn(listOf(WITHDRAWN, OTHER_WITHDRAWN))
        `when`(storage.deleteUserDir(WITHDRAWN)).thenThrow(UncheckedIOException(AccessDeniedException("$WITHDRAWN")))
        `when`(storage.deleteUserDir(OTHER_WITHDRAWN)).thenReturn(4)
        users(active = emptyList(), withdrawn = listOf(WITHDRAWN, OTHER_WITHDRAWN))

        val result = cleaner(storage).clean()

        verify(storage).deleteUserDir(OTHER_WITHDRAWN)
        assertThat(result).isEqualTo(PhotoFileCleaner.Result(deletedUserDirs = 1, deletedFiles = 4))
    }

    @Test
    fun `사용자 id 형식이 아닌 폴더와 PHOTO_DIR 바로 아래 파일은 건드리지 않는다`() {
        file("README.txt", OLD)
        file("lost+found/a.jpg", OLD)
        file("007/a.jpg", OLD)
        file("0/a.jpg", OLD)

        val result = cleaner().clean()

        for (path in listOf("README.txt", "lost+found/a.jpg", "007/a.jpg", "0/a.jpg")) {
            assertThat(root.resolve(path)).exists()
        }
        assertThat(result).isEqualTo(PhotoFileCleaner.Result())
        verifyNoInteractions(userService)
    }

    @Test
    fun `심볼릭 링크를 따라 PHOTO_DIR 밖의 파일을 지우지 않는다`() {
        users(active = emptyList(), withdrawn = listOf(WITHDRAWN, OTHER_WITHDRAWN))
        val outsideFile = Files.writeString(outside.resolve("keep.jpg"), "x")
        // 사용자 폴더 자리에 있는 링크는 사용자 폴더로 보지 않아요
        Files.createSymbolicLink(root.resolve("$OTHER_WITHDRAWN"), outside)
        // 탈퇴한 사용자의 폴더를 지울 때 안에 있는 링크는 링크만 지워요
        file("$WITHDRAWN/2.jpg", OLD)
        Files.createSymbolicLink(root.resolve("$WITHDRAWN/dir-link"), outside)
        Files.createSymbolicLink(root.resolve("$WITHDRAWN/file-link.jpg"), outsideFile)

        val result = cleaner().clean()

        assertThat(outsideFile).exists().hasContent("x")
        assertThat(root.resolve("$OTHER_WITHDRAWN")).isSymbolicLink()
        assertThat(Files.exists(root.resolve("$WITHDRAWN"), LinkOption.NOFOLLOW_LINKS)).isFalse()
        assertThat(result).isEqualTo(PhotoFileCleaner.Result(deletedUserDirs = 1, deletedFiles = 3))
    }

    @Test
    fun `PHOTO_DIR 밖을 가리키는 경로는 지우지 않고 거부한다`() {
        val outsideFile = Files.writeString(outside.resolve("keep.jpg"), "x")

        assertThatThrownBy { storage().delete("../outside/keep.jpg") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { storage().delete("$ACTIVE/../../outside/keep.jpg") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThat(outsideFile).exists()
    }

    @Test
    fun `기동 이벤트에서는 바로 정리하지 않고 스케줄러에 넘긴다`() {
        users(active = emptyList(), withdrawn = listOf(WITHDRAWN))
        file("$WITHDRAWN/2.jpg", OLD)
        val cleaner = cleaner()

        cleaner.cleanOnStartup()

        assertThat(root.resolve("$WITHDRAWN")).exists()
        val task = ArgumentCaptor.forClass(Runnable::class.java)
        verify(taskScheduler).schedule(task.capture(), eq(NOW))
        task.value.run()
        assertThat(root.resolve("$WITHDRAWN")).doesNotExist()
    }

    @Test
    fun `설정을 끄면 기동 때도 매일도 정리하지 않는다`() {
        users(active = emptyList(), withdrawn = listOf(WITHDRAWN))
        file("$WITHDRAWN/2.jpg", OLD)
        val cleaner = cleaner(enabled = false)

        cleaner.cleanOnStartup()
        cleaner.cleanDaily()

        verifyNoInteractions(taskScheduler, userService)
        assertThat(root.resolve("$WITHDRAWN/2.jpg")).exists()
    }

    @Test
    fun `PHOTO_DIR가 아직 없으면 아무것도 하지 않는다`() {
        val result = cleaner(storage(tempDir.resolve("not-yet"))).clean()

        assertThat(result).isEqualTo(PhotoFileCleaner.Result())
        verifyNoInteractions(userService, photoRepository)
    }

    private fun cleaner(
        storage: PhotoStorage = storage(),
        enabled: Boolean = true,
    ) = PhotoFileCleaner(photoRepository, storage, userService, clock, taskScheduler, properties(root, enabled))

    private fun storage(dir: Path = root) = LocalPhotoStorage(properties(dir, enabled = true))

    private fun properties(
        dir: Path,
        enabled: Boolean,
    ) = KkulevelProperties(
        session = KkulevelProperties.Session(absoluteTimeout = Duration.ofDays(30)),
        fcm = KkulevelProperties.Fcm(credentialsPath = "unused.json"),
        photo = KkulevelProperties.Photo(dir = dir.toString(), cleanup = KkulevelProperties.Photo.Cleanup(enabled)),
    )

    private fun users(
        active: List<Long>,
        withdrawn: List<Long>,
    ) {
        `when`(userService.findActiveUsers(anyCollection())).thenReturn(active.map { ActiveUser(it, "테스트$it") })
        `when`(userService.findWithdrawnUserIds(anyCollection())).thenReturn(withdrawn.toSet())
    }

    private fun rows(
        userId: Long,
        imagePath: String,
        thumbPath: String,
    ) {
        val now = OffsetDateTime.now()
        `when`(photoRepository.findAllByUserIdOrderByLevelAscSlotAsc(userId))
            .thenReturn(listOf(LevelPhoto(userId, 1, 1, imagePath, thumbPath, now, now)))
    }

    private fun file(
        path: String,
        modifiedAt: Instant,
    ) {
        val target = root.resolve(path)
        Files.createDirectories(target.parent)
        Files.writeString(target, path)
        Files.setLastModifiedTime(target, FileTime.from(modifiedAt))
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-13T00:00:00Z")
        val OLD: Instant = NOW.minus(Duration.ofDays(3))
        const val ACTIVE = 7L
        const val WITHDRAWN = 8L
        const val MISSING = 9L
        const val OTHER_WITHDRAWN = 10L
    }
}
