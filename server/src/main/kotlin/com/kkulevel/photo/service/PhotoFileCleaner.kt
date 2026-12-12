package com.kkulevel.photo.service

import com.kkulevel.auth.service.UserService
import com.kkulevel.common.config.KkulevelProperties
import com.kkulevel.photo.domain.LevelPhotoRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.TaskScheduler
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * `PHOTO_DIR`에 남은 탈퇴한 사용자의 사진 폴더를 지워요 (#316). 서버가 뜰 때 한 번, 그 뒤로 매일 4시(KST)에 돌아요.
 * #296 전에 탈퇴한 사용자의 파일은 V17이 행만 지워서 남아 있었어요.
 *
 * - `users` 행이 있고 `deleted_at`이 있는 사용자(탈퇴 확인)의 폴더만 통째로 지워요. 탈퇴는 되돌릴 수 없어서,
 *   빈 DB나 옛 dump로 떠도 지우는 폴더는 지금도 탈퇴한 사용자 것이에요.
 * - `users` 행이 없는 사용자의 폴더는 지우지 않고 WARN으로 남겨요. DB가 비었거나 잘못 연결됐을 수 있어요.
 * - 활동 중인 사용자의 폴더에서 `level_photos`에 없는 파일은 지우지 않고 INFO로 개수와 경로만 남겨요.
 *   올리는 중인 사진은 파일을 먼저 쓰고 행을 나중에 커밋해서, [ORPHAN_MIN_AGE]가 지난 파일만 알려요.
 *
 * `PHOTO_DIR`에는 레벨 사진만 있어요. 프로필 사진(`users.profile_image_path`)은 앱이 보낸 문자열이고 여기 저장하지 않아요.
 */
@Service
class PhotoFileCleaner(
    private val photoRepository: LevelPhotoRepository,
    private val photoStorage: PhotoStorage,
    private val userService: UserService,
    private val clock: Clock,
    private val taskScheduler: TaskScheduler,
    private val properties: KkulevelProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 기동을 막지 않게 스케줄러 스레드로 넘겨요. 매일 도는 작업과 같은 스레드라 둘이 겹치지 않아요. */
    @EventListener(ApplicationReadyEvent::class)
    fun cleanOnStartup() {
        if (!enabled()) return
        taskScheduler.schedule({ cleanAndLog() }, clock.instant())
    }

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    fun cleanDaily() {
        if (enabled()) cleanAndLog()
    }

    /** 사용자 확인이 실패하면 아무것도 지우지 않고 예외를 던져요. 폴더 하나를 지우다 실패하면 로그를 남기고 나머지를 계속해요. */
    fun clean(): Result {
        val userIds = photoStorage.listUserIds()
        if (userIds.isEmpty()) return Result()
        // 지우기 전에 사용자 확인을 모두 끝내요. 여기서 실패하면 하나도 지우지 않아요
        val withdrawn = userService.findWithdrawnUserIds(userIds)
        val active = userService.findActiveUsers(userIds).mapTo(HashSet()) { it.id }
        val cutoff = clock.instant().minus(ORPHAN_MIN_AGE)

        var result = Result()
        for (userId in userIds) {
            try {
                result +=
                    when (userId) {
                        in withdrawn -> {
                            deleteWithdrawn(userId)
                        }

                        in active -> {
                            reportOrphans(userId, cutoff)
                        }

                        else -> {
                            log.warn("Photo cleanup: kept folder of user without users row: userId={}", userId)
                            Result(unknownUserDirs = 1)
                        }
                    }
            } catch (e: Exception) {
                log.warn("Photo cleanup failed for user folder: userId={}", userId, e)
            }
        }
        return result
    }

    private fun deleteWithdrawn(userId: Long): Result {
        val files = photoStorage.deleteUserDir(userId)
        log.info("Photo cleanup: deleted folder of withdrawn user: userId={}, files={}", userId, files)
        return Result(deletedUserDirs = 1, deletedFiles = files)
    }

    private fun reportOrphans(
        userId: Long,
        cutoff: Instant,
    ): Result {
        val kept = photoRepository.findAllByUserIdOrderByLevelAscSlotAsc(userId).flatMapTo(HashSet()) { listOf(it.imagePath, it.thumbPath) }
        val orphans =
            photoStorage
                .listFiles(userId)
                .filter { it.path !in kept && it.modifiedAt < cutoff }
                .map { it.path }
                .sorted()
        if (orphans.isNotEmpty()) {
            log.info("Photo cleanup: kept {} files without level_photos rows: userId={}, paths={}", orphans.size, userId, orphans)
        }
        return Result(orphanFiles = orphans.size)
    }

    private fun cleanAndLog() {
        try {
            val result = clean()
            log.info(
                "Photo cleanup: deleted {} withdrawn user folders ({} files); kept {} folders without users row and {} files without rows",
                result.deletedUserDirs,
                result.deletedFiles,
                result.unknownUserDirs,
                result.orphanFiles,
            )
        } catch (e: Exception) {
            log.error("Photo cleanup failed before deleting anything", e)
        }
    }

    private fun enabled() = properties.photo.cleanup.enabled

    /** 지운 탈퇴자 폴더와 그 안의 파일 수, 남긴 `users` 행 없는 폴더 수, 남긴 행 없는 파일 수예요. */
    data class Result(
        val deletedUserDirs: Int = 0,
        val deletedFiles: Int = 0,
        val unknownUserDirs: Int = 0,
        val orphanFiles: Int = 0,
    ) {
        operator fun plus(other: Result) =
            Result(
                deletedUserDirs + other.deletedUserDirs,
                deletedFiles + other.deletedFiles,
                unknownUserDirs + other.unknownUserDirs,
                orphanFiles + other.orphanFiles,
            )
    }

    companion object {
        val ORPHAN_MIN_AGE: Duration = Duration.ofHours(24)
    }
}
