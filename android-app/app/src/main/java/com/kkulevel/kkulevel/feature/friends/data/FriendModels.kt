package com.kkulevel.kkulevel.feature.friends.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /friends`의 항목. 서버 `FriendResponse`와 같아요 */
@Serializable
data class Friend(
    @SerialName("user_id") val userId: Long,
    @SerialName("nickname") val nickname: String,
    @SerialName("appointment_count") val appointmentCount: Int,
)

@Serializable
data class FriendsResponse(
    @SerialName("items") val items: List<Friend>,
)

/** `GET /friends/requests`의 항목 */
@Serializable
data class FriendRequest(
    @SerialName("request_id") val requestId: Long,
    @SerialName("user_id") val userId: Long,
    @SerialName("nickname") val nickname: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class FriendRequestsResponse(
    @SerialName("items") val items: List<FriendRequest>,
)

/** `GET /users/me/friend-code` */
@Serializable
data class FriendCodeResponse(
    @SerialName("friend_code") val friendCode: String,
)

/** `POST /friends` */
@Serializable
data class AddFriendRequest(
    @SerialName("friend_code") val friendCode: String,
)

/** `POST /friends`의 결과. 상대가 먼저 보낸 요청이 있었으면 바로 친구가 돼서 `accepted`예요 */
@Serializable
data class AddFriendResponse(
    @SerialName("status") val status: String,
) {
    val becameFriends: Boolean get() = status == ACCEPTED

    companion object {
        const val PENDING = "pending"
        const val ACCEPTED = "accepted"
    }
}

/** `GET /friends/requests/sent`의 항목. [userId]·[nickname]은 요청을 받은 사람이에요 */
@Serializable
data class SentFriendRequest(
    @SerialName("request_id") val requestId: Long,
    @SerialName("user_id") val userId: Long,
    @SerialName("nickname") val nickname: String,
    @SerialName("created_at") val createdAt: String,
)

/** `GET /friends/blocks`의 항목. 내가 차단한 사람이에요 */
@Serializable
data class BlockedUser(
    @SerialName("user_id") val userId: Long,
    @SerialName("nickname") val nickname: String,
    @SerialName("blocked_at") val blockedAt: String,
)
