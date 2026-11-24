package com.kkulevel.photo.dto

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min

/**
 * 사진을 다른 칸으로 옮겨요. `slot`만 주면 같은 레벨 안에서, `level`만 주면 그 레벨의 빈 칸으로 옮겨요.
 * 옮길 칸에 이미 사진이 있으면 409예요.
 */
data class UpdatePhotoRequest(
    @field:Min(1) @field:Max(5)
    val level: Int? = null,
    @field:Min(1) @field:Max(3)
    val slot: Int? = null,
) {
    @get:AssertTrue(message = "level or slot is required")
    val hasChange: Boolean
        get() = level != null || slot != null
}
