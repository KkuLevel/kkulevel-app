package com.kkulevel.kkulevel.feature.friends

import com.kkulevel.kkulevel.feature.friends.data.BlockedUser
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** 해제가 실패했을 때 스낵바로 알릴 내용 */
enum class UnblockError {
    /** 네트워크 등. 잠시 뒤에 다시 하면 돼요 */
    Failed,

    /** 이미 풀린 사람이에요 (FRIEND_NOT_FOUND) */
    AlreadyUnblocked,
}

data class FriendBlocksUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val blocked: List<BlockedUser> = emptyList(),
    /** 해제를 보내는 중인 사람. 알약을 막는 데 써요 */
    val pendingUserIds: Set<Long> = emptySet(),
    val actionError: UnblockError? = null,
)

/** "M월 d일에 차단"에 쓸 날짜예요. 기기 시간대의 날짜로 바꾸고, 읽지 못하면 null이에요 */
internal fun blockedDate(blockedAt: String, zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
    try {
        OffsetDateTime.parse(blockedAt).atZoneSameInstant(zone).toLocalDate()
    } catch (e: DateTimeParseException) {
        null
    }
