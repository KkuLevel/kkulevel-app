package com.kkulevel.common.dto

/** 목록 응답은 배열을 그대로 내보내지 않고 `{"items": [...]}`로 감싸요. */
data class ItemsResponse<T>(
    val items: List<T>,
)
