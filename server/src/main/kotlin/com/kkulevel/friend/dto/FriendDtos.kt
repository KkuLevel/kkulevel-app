package com.kkulevel.friend.dto

import com.kkulevel.friend.domain.FriendshipStatus
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.OffsetDateTime

/** 입력은 `users.friend_code` 컬럼 길이까지만 받아요 */
private const val FRIEND_CODE_MAX_INPUT_LENGTH = 16

/** `GET /users/me/friend-code` (09 친구 추가 창). */
@Schema(description = "내 친구 코드")
data class FriendCodeResponse(
    @field:Schema(description = "내 친구 코드 8자리. 처음 조회할 때 만들고 그 뒤로 바뀌지 않아요", example = "KX7M2Q9A")
    val friendCode: String,
)

/** `POST /friends`. 대소문자는 구분하지 않아요. */
@Schema(description = "친구 코드로 친구 요청 보내기")
data class AddFriendRequest(
    @field:Schema(
        description = "상대의 친구 코드. 앞뒤 공백은 무시하고 대소문자는 구분하지 않아요",
        maxLength = FRIEND_CODE_MAX_INPUT_LENGTH,
        example = "KX7M2Q9A",
    )
    @field:NotBlank
    @field:Size(max = FRIEND_CODE_MAX_INPUT_LENGTH)
    val friendCode: String,
)

/** `POST /friends`의 결과. */
@Schema(description = "친구 요청 결과")
data class AddFriendResponse(
    @field:Schema(
        description =
            "pending: 요청을 보냈어요. 상대가 수락하면 친구가 돼요. " +
                "accepted: 상대가 먼저 보낸 요청이 있어서 바로 친구가 됐어요",
        allowableValues = ["pending", "accepted"],
        example = "pending",
    )
    val status: FriendshipStatus,
)

/** `GET /friends`의 한 줄 (09 친구 목록). */
@Schema(description = "친구 한 명")
data class FriendResponse(
    @field:Schema(description = "친구의 사용자 id. 삭제·차단할 때 경로에 넣어요", example = "12")
    val userId: Long,
    @field:Schema(description = "닉네임. 닉네임을 정하기 전인 사용자면 빈 문자열이에요", example = "민지")
    val nickname: String,
    @field:Schema(description = "둘 다 참여한 약속 수. 취소된 약속과 거절한 약속은 세지 않아요", example = "3")
    val appointmentCount: Int,
)

/** `GET /friends/requests`의 한 줄 (09 받은 요청). */
@Schema(description = "받은 친구 요청 하나")
data class FriendRequestResponse(
    @field:Schema(description = "요청 id. 수락·거절할 때 경로에 넣어요", example = "5")
    val requestId: Long,
    @field:Schema(description = "요청한 사람의 사용자 id", example = "11")
    val userId: Long,
    @field:Schema(description = "요청한 사람의 닉네임. 닉네임을 정하기 전인 사용자면 빈 문자열이에요", example = "지훈")
    val nickname: String,
    @field:Schema(description = "요청한 시각", example = "2026-12-09T10:00:00+09:00")
    val createdAt: OffsetDateTime,
)

/** `GET /friends/requests/sent`의 한 줄 (09 보낸 요청). 받은 요청과 같은 모양이고 사용자는 받는 사람이에요. */
@Schema(description = "보낸 친구 요청 하나")
data class SentFriendRequestResponse(
    @field:Schema(description = "요청 id. 취소할 때 경로에 넣어요", example = "5")
    val requestId: Long,
    @field:Schema(description = "요청을 받는 사람의 사용자 id", example = "12")
    val userId: Long,
    @field:Schema(description = "받는 사람의 닉네임. 닉네임을 정하기 전인 사용자면 빈 문자열이에요", example = "민지")
    val nickname: String,
    @field:Schema(description = "요청한 시각", example = "2026-12-09T10:00:00+09:00")
    val createdAt: OffsetDateTime,
)

/** `GET /friends/blocks`의 한 줄 (09 차단 목록). */
@Schema(description = "내가 차단한 사람 한 명")
data class BlockedUserResponse(
    @field:Schema(description = "차단한 사람의 사용자 id. 차단을 풀 때 경로에 넣어요", example = "13")
    val userId: Long,
    @field:Schema(description = "닉네임. 닉네임을 정하기 전인 사용자면 빈 문자열이에요", example = "지훈")
    val nickname: String,
    @field:Schema(description = "차단한 시각", example = "2026-12-10T21:30:00+09:00")
    val blockedAt: OffsetDateTime,
)
