package com.kkulevel.kkulevel.data.fake

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.model.PhotoLimits
import com.kkulevel.kkulevel.data.repository.SharedStatePhotoRepository
import java.time.Clock
import java.time.OffsetDateTime

/**
 * 메모리에만 저장하는 사진 저장소예요. 칸 배정과 오류 코드는 서버를 따라 해요.
 * 주소는 서버 경로 모양이지만 실제 이미지는 없어요.
 */
class FakePhotoRepository(
    private val clock: Clock = seoulClock(),
    private val latencyMillis: Long = 0,
) : SharedStatePhotoRepository() {
    private val lock = Any()
    private val photos = mutableListOf<LevelPhoto>()
    private var nextId = 100L
    private var urlVersion = 0L

    init {
        // 레벨마다 사진 수를 다르게 해서 빈 칸, 일부, 가득 찬 경우를 모두 볼 수 있어요
        val counts = mapOf(1 to 2, 2 to 1, 3 to 3, 4 to 1, 5 to 0)
        var id = 1L
        for ((level, count) in counts) {
            for (slot in 1..count) photos += newPhoto(id++, level, slot)
        }
    }

    private val seedPhotos = photos.toList()

    override fun resetAccountData() {
        synchronized(lock) {
            photos.clear()
            photos.addAll(seedPhotos)
            nextId = 100L
        }
    }

    override suspend fun fetchPhotos(level: Int?): List<LevelPhoto> {
        fakeLatency(latencyMillis)
        return synchronized(lock) { photos.filter { level == null || it.level == level } }
    }

    override suspend fun uploadPhoto(
        level: Int,
        file: PhotoFile,
        slot: Int?,
    ): LevelPhoto {
        fakeLatency(latencyMillis)
        requireValid(level, slot)
        return synchronized(lock) {
            if (file.bytes.isEmpty()) throw KkuApiException("PHOTO_INVALID_FILE", 400)
            newPhoto(nextId++, level, targetSlot(level, slot)).also { photos += it }
        }
    }

    override suspend fun movePhoto(
        id: Long,
        level: Int?,
        slot: Int?,
    ): LevelPhoto {
        fakeLatency(latencyMillis)
        if (level == null && slot == null) throw KkuApiException("INVALID_REQUEST", 400)
        if (level != null && level !in PhotoLimits.levels) throw KkuApiException("INVALID_REQUEST", 400)
        if (slot != null && slot !in PhotoLimits.slots) throw KkuApiException("INVALID_REQUEST", 400)
        return synchronized(lock) {
            val current = find(id)
            val targetLevel = level ?: current.level
            if (targetLevel == current.level && (slot == null || slot == current.slot)) return@synchronized current
            val moved =
                current.copy(level = targetLevel, slot = targetSlot(targetLevel, slot)).withUrls()
            photos[photos.indexOf(current)] = moved
            moved
        }
    }

    override suspend fun replacePhotoFile(
        id: Long,
        file: PhotoFile,
    ): LevelPhoto {
        fakeLatency(latencyMillis)
        return synchronized(lock) {
            if (file.bytes.isEmpty()) throw KkuApiException("PHOTO_INVALID_FILE", 400)
            val current = find(id)
            val replaced = current.withUrls()
            photos[photos.indexOf(current)] = replaced
            replaced
        }
    }

    override suspend fun deletePhoto(id: Long) {
        fakeLatency(latencyMillis)
        synchronized(lock) { photos.remove(find(id)) }
    }

    private fun newPhoto(
        id: Long,
        level: Int,
        slot: Int,
    ) = LevelPhoto(id, level, slot, "", "", OffsetDateTime.now(clock)).withUrls()

    /** 서버처럼 사진이 바뀔 때마다 `v`가 달라져요 */
    private fun LevelPhoto.withUrls(): LevelPhoto {
        val version = clock.millis() + (urlVersion++)
        return copy(imageUrl = "/photos/$id/image?v=$version", thumbUrl = "/photos/$id/thumb?v=$version")
    }

    private fun find(id: Long): LevelPhoto =
        photos.firstOrNull { it.id == id } ?: throw KkuApiException("PHOTO_NOT_FOUND", 404)

    private fun targetSlot(
        level: Int,
        slot: Int?,
    ): Int {
        val used = photos.filter { it.level == level }.map { it.slot }.toSet()
        if (slot != null) {
            if (slot in used) throw KkuApiException("PHOTO_SLOT_TAKEN", 409)
            return slot
        }
        return PhotoLimits.slots.firstOrNull { it !in used } ?: throw KkuApiException("PHOTO_SLOT_FULL", 409)
    }

    private fun requireValid(
        level: Int,
        slot: Int?,
    ) {
        if (level !in PhotoLimits.levels || (slot != null && slot !in PhotoLimits.slots)) {
            throw KkuApiException("INVALID_REQUEST", 400)
        }
    }
}
