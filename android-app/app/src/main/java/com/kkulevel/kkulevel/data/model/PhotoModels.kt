package com.kkulevel.kkulevel.data.model

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

/** 레벨 1~5, 레벨마다 칸 1~3 */
object PhotoLimits {
    val levels = 1..5
    val slots = 1..3
    const val SLOTS_PER_LEVEL = 3
}

/**
 * 레벨별 내 사진 한 장 (`GET /photos`의 항목).
 * [imageUrl], [thumbUrl]은 서버 base URL 뒤에 붙이는 경로예요 (`/photos/7/image?v=...`). 받을 때도 인증 헤더가 필요해요.
 */
@Serializable
data class LevelPhoto(
    @SerialName("id") val id: Long,
    @SerialName("level") val level: Int,
    @SerialName("slot") val slot: Int,
    @SerialName("image_url") val imageUrl: String,
    @SerialName("thumb_url") val thumbUrl: String,
    @Contextual @SerialName("created_at") val createdAt: OffsetDateTime,
)

/** `PATCH /photos/{id}`. level이나 slot 중 하나는 있어야 해요. */
@Serializable
data class UpdatePhotoRequest(
    @SerialName("level") val level: Int? = null,
    @SerialName("slot") val slot: Int? = null,
)

/** 올릴 사진 파일. multipart로 보내는 일은 서버 구현이 해요. */
class PhotoFile(
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
)
