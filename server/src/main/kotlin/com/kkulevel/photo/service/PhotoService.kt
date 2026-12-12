package com.kkulevel.photo.service

import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.photo.domain.LevelPhoto
import com.kkulevel.photo.domain.LevelPhotoRepository
import com.kkulevel.photo.domain.PhotoImageProcessor
import com.kkulevel.photo.dto.LevelPhotoResponse
import org.slf4j.LoggerFactory
import org.springframework.core.io.Resource
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.OffsetDateTime

@Service
@Transactional(readOnly = true)
class PhotoService(
    private val photoRepository: LevelPhotoRepository,
    private val photoStorage: PhotoStorage,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun list(
        userId: Long,
        level: Int?,
    ): List<LevelPhotoResponse> {
        val photos =
            if (level == null) {
                photoRepository.findAllByUserIdOrderByLevelAscSlotAsc(userId)
            } else {
                photoRepository.findAllByUserIdAndLevelOrderBySlotAsc(userId, level)
            }
        return photos.map(LevelPhotoResponse::from)
    }

    /** [slot]이 없으면 그 레벨의 가장 앞 빈 칸에 넣어요. 칸이 다 찼으면 `PHOTO_SLOT_FULL`, 고른 칸이 차 있으면 `PHOTO_SLOT_TAKEN`이에요. */
    @Transactional
    fun create(
        userId: Long,
        level: Int,
        slot: Int?,
        file: ByteArray,
    ): LevelPhotoResponse {
        val targetSlot = slot?.also { requireFree(userId, level, it) } ?: firstFreeSlot(userId, level)
        // 칸을 먼저 확인하고 이미지를 변환해요. 가득 찬 레벨에 올리면 디코딩 없이 바로 409예요
        val processed = PhotoImageProcessor.process(file)

        val now = OffsetDateTime.now()
        val photo =
            saveChecked(
                LevelPhoto(
                    userId = userId,
                    level = level,
                    slot = targetSlot,
                    imagePath = "",
                    thumbPath = "",
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        // 파일 경로에 사진 id가 들어가서 저장한 뒤에 정해요
        photo.assignFiles(imagePathOf(photo), thumbPathOf(photo), now)
        writeFiles(photo, processed.image, processed.thumb)
        return LevelPhotoResponse.from(photo)
    }

    @Transactional
    fun move(
        userId: Long,
        photoId: Long,
        level: Int?,
        slot: Int?,
    ): LevelPhotoResponse {
        val photo = getOwned(userId, photoId)
        val targetLevel = level ?: photo.level
        if (targetLevel == photo.level && (slot == null || slot == photo.slot)) {
            return LevelPhotoResponse.from(photo)
        }
        val targetSlot = slot?.also { requireFree(userId, targetLevel, it) } ?: firstFreeSlot(userId, targetLevel)
        photo.moveTo(targetLevel, targetSlot)
        saveChecked(photo)
        return LevelPhotoResponse.from(photo)
    }

    /** 같은 칸에 새 사진을 넣어요. 파일 경로는 그대로고 URL의 `v`가 바뀌어요. */
    @Transactional
    fun replaceFile(
        userId: Long,
        photoId: Long,
        file: ByteArray,
    ): LevelPhotoResponse {
        val photo = getOwned(userId, photoId)
        val processed = PhotoImageProcessor.process(file)
        photo.assignFiles(photo.imagePath, photo.thumbPath, OffsetDateTime.now())
        writeFiles(photo, processed.image, processed.thumb)
        return LevelPhotoResponse.from(photo)
    }

    @Transactional
    fun delete(
        userId: Long,
        photoId: Long,
    ) {
        deleteWithFiles(listOf(getOwned(userId, photoId)))
    }

    /** 탈퇴한 사용자의 사진을 모두 지워요. 탈퇴 트랜잭션 안에서 부르고, 파일은 커밋한 뒤에 지워요 (internal-api §9). */
    @Transactional
    fun deleteAllOf(userId: Long) {
        deleteWithFiles(photoRepository.findAllByUserIdOrderByLevelAscSlotAsc(userId))
    }

    fun loadImage(
        userId: Long,
        photoId: Long,
    ): Resource = loadFile(getOwned(userId, photoId).imagePath)

    fun loadThumb(
        userId: Long,
        photoId: Long,
    ): Resource = loadFile(getOwned(userId, photoId).thumbPath)

    private fun getOwned(
        userId: Long,
        photoId: Long,
    ): LevelPhoto {
        val photo =
            photoRepository.findByIdOrNull(photoId)
                ?: throw ApiException(ErrorCode.PHOTO_NOT_FOUND, "photo $photoId not found")
        if (photo.userId != userId) throw ApiException(ErrorCode.PHOTO_FORBIDDEN)
        return photo
    }

    private fun firstFreeSlot(
        userId: Long,
        level: Int,
    ): Int {
        val used = photoRepository.findAllByUserIdAndLevelOrderBySlotAsc(userId, level).map { it.slot }.toSet()
        return (LevelPhoto.MIN_SLOT..LevelPhoto.MAX_SLOT).firstOrNull { it !in used }
            ?: throw ApiException(ErrorCode.PHOTO_SLOT_FULL, "level $level already has ${LevelPhoto.MAX_SLOT} photos")
    }

    private fun requireFree(
        userId: Long,
        level: Int,
        slot: Int,
    ) {
        if (photoRepository.existsByUserIdAndLevelAndSlot(userId, level, slot)) {
            throw ApiException(ErrorCode.PHOTO_SLOT_TAKEN, "level $level slot $slot is taken")
        }
    }

    /** 확인과 저장 사이에 같은 칸으로 요청이 겹치면 UQ(user_id, level, slot)가 막아요. 그때도 409로 돌려줘요. */
    private fun saveChecked(photo: LevelPhoto): LevelPhoto =
        try {
            photoRepository.saveAndFlush(photo)
        } catch (e: DataIntegrityViolationException) {
            throw ApiException(ErrorCode.PHOTO_SLOT_TAKEN, "level ${photo.level} slot ${photo.slot} is taken")
        }

    private fun deleteWithFiles(photos: List<LevelPhoto>) {
        if (photos.isEmpty()) return
        photoRepository.deleteAll(photos)
        // 커밋이 실패하면 사진이 남아 있어야 하니 파일은 커밋한 뒤에 지워요
        // 커밋한 뒤라 파일 하나를 못 지워도 응답을 실패로 바꾸지 않고 로그만 남기고 나머지를 지워요
        val paths = photos.flatMap { listOf(it.imagePath, it.thumbPath) }
        afterCommit {
            paths.forEach { path ->
                runCatching { photoStorage.delete(path) }.onFailure { log.warn("could not delete photo file: {}", path, it) }
            }
        }
    }

    private fun writeFiles(
        photo: LevelPhoto,
        image: ByteArray,
        thumb: ByteArray,
    ) {
        photoStorage.save(photo.imagePath, image)
        photoStorage.save(photo.thumbPath, thumb)
    }

    private fun loadFile(path: String): Resource =
        photoStorage.load(path) ?: run {
            log.warn("photo file is missing: {}", path)
            throw ApiException(ErrorCode.PHOTO_NOT_FOUND, "photo file not found")
        }

    private fun afterCommit(action: () -> Unit) {
        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() = action()
            },
        )
    }

    companion object {
        /** 저장 경로 규칙: `{user_id}/{photo_id}.jpg`, `{user_id}/{photo_id}_thumb.jpg` (PHOTO_DIR 기준) */
        fun imagePathOf(photo: LevelPhoto) = "${photo.userId}/${photo.id}.jpg"

        fun thumbPathOf(photo: LevelPhoto) = "${photo.userId}/${photo.id}_thumb.jpg"
    }
}
