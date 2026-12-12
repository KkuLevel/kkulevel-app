package com.kkulevel.kkulevel.feature.friends.data

/** 친구 API 초안 (09). 서버에 아직 없어서 가짜 구현만 있어요 */
interface FriendRepository {
    /** `GET /friends` */
    suspend fun getFriends(): FriendsResponse

    /** `GET /friends/requests` */
    suspend fun getRequests(): FriendRequestsResponse

    /** `GET /users/me/friend-code` */
    suspend fun getMyFriendCode(): FriendCodeResponse

    /** `POST /friends`. 실패하면 [FriendApiException]을 던져요 */
    suspend fun addFriend(request: AddFriendRequest)

    /** `POST /friends/requests/{id}/accept` */
    suspend fun acceptRequest(requestId: Long)

    /** `POST /friends/requests/{id}/decline` */
    suspend fun declineRequest(requestId: Long)

    /** `DELETE /friends/{user_id}` */
    suspend fun deleteFriend(userId: Long)

    /** `POST /friends/{user_id}/block` */
    suspend fun blockFriend(userId: Long)
}

/** 서버의 상태 코드와 에러 코드를 따라 해요 */
class FriendApiException(
    val statusCode: Int,
    val code: String,
) : RuntimeException("$statusCode $code") {
    companion object {
        const val FRIEND_CODE_NOT_FOUND = "friend_code_not_found"
        const val CANNOT_ADD_SELF = "cannot_add_self"
        const val ALREADY_FRIEND = "already_friend"
    }
}
