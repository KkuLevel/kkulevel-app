package com.kkulevel.kkulevel.feature.friends.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /friends`의 항목. 서버에 아직 없는 API라 초안 모양이에요 */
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
