package com.kkulevel.kkulevel.feature.mypage

data class KkuLevelPhoto(val id: Long, val level: Int, val slot: Int, val imageUrl: String, val thumbUrl: String)

internal val levelLabels = listOf("집 앞 편의점", "동네 카페", "친구랑 저녁 약속", "데이트·소개팅", "꾸꾸꾸꾸꾸")

internal fun openSlot(photos: List<KkuLevelPhoto>, level: Int, preferred: Int? = null): Int? {
    val occupied = photos.filter { it.level == level }.mapTo(mutableSetOf(), KkuLevelPhoto::slot)
    if (preferred != null && preferred in 1..3 && preferred !in occupied) return preferred
    return (1..3).firstOrNull { it !in occupied }
}
