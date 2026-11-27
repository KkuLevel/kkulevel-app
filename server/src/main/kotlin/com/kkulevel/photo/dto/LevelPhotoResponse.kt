package com.kkulevel.photo.dto

import com.kkulevel.photo.domain.LevelPhoto
import java.time.OffsetDateTime

/**
 * `image_url`, `thumb_url`은 서버 base URL 뒤에 붙이는 경로예요 (예: `/photos/7/image?v=1763452800000`).
 * 파일을 받을 때도 `Authorization` 헤더가 필요해요. `v`는 사진을 교체하면 바뀌어서 앱 이미지 캐시가 새 사진을 받아요.
 */
data class LevelPhotoResponse(
    val id: Long,
    val level: Int,
    val slot: Int,
    val imageUrl: String,
    val thumbUrl: String,
    val createdAt: OffsetDateTime,
) {
    companion object {
        fun from(photo: LevelPhoto): LevelPhotoResponse {
            val version = photo.updatedAt.toInstant().toEpochMilli()
            return LevelPhotoResponse(
                id = photo.id,
                level = photo.level,
                slot = photo.slot,
                imageUrl = "/photos/${photo.id}/image?v=$version",
                thumbUrl = "/photos/${photo.id}/thumb?v=$version",
                createdAt = photo.createdAt,
            )
        }
    }
}
