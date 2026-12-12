package com.kkulevel.kkulevel.feature.friends.data

import com.kkulevel.kkulevel.core.network.KkuApiException

/** 친구 API (09). 서버 `FriendController`와 경로·필드가 같아요. 실패하면 [KkuApiException]을 던져요 */
interface FriendRepository {
    /** `GET /friends` */
    suspend fun getFriends(): FriendsResponse

    /** `GET /friends/requests` */
    suspend fun getRequests(): FriendRequestsResponse

    /** `GET /friends/requests/sent`. 내가 보내고 아직 응답이 없는 요청, 최신순 */
    suspend fun getSentRequests(): List<SentFriendRequest>

    /** `GET /friends/blocks`. 내가 차단한 사람, 최신순 */
    suspend fun getBlockedUsers(): List<BlockedUser>

    /** `GET /users/me/friend-code` */
    suspend fun getMyFriendCode(): FriendCodeResponse

    /** `POST /friends`. 요청을 보내요. 상대가 수락해야 친구 목록에 보여요 */
    suspend fun addFriend(request: AddFriendRequest): AddFriendResponse

    /** `POST /friends/requests/{id}/accept` */
    suspend fun acceptRequest(requestId: Long)

    /** `POST /friends/requests/{id}/decline` */
    suspend fun declineRequest(requestId: Long)

    /** `DELETE /friends/{user_id}` */
    suspend fun deleteFriend(userId: Long)

    /** `POST /friends/{user_id}/block` */
    suspend fun blockFriend(userId: Long)

    /** `DELETE /friends/requests/{id}`. 이미 처리된 요청이면 [FriendErrorCodes.FRIEND_REQUEST_NOT_FOUND] */
    suspend fun cancelRequest(requestId: Long)

    /** `DELETE /friends/{user_id}/block`. 풀어도 친구 목록에는 돌아오지 않아요. 차단한 사람이 아니면 [FriendErrorCodes.FRIEND_NOT_FOUND] */
    suspend fun unblock(userId: Long)
}

/** 친구 API가 돌려주는 에러 코드예요. 서버 `ErrorCode`와 같아요 */
object FriendErrorCodes {
    /** 없는 코드이거나 상대가 나를 차단했어요 (404) */
    const val FRIEND_CODE_NOT_FOUND = "FRIEND_CODE_NOT_FOUND"

    /** 내 코드예요 (400) */
    const val CANNOT_ADD_SELF = "CANNOT_ADD_SELF"

    /** 이미 친구예요 (409) */
    const val ALREADY_FRIEND = "ALREADY_FRIEND"

    /** 이미 보낸 요청이 있어요 (409) */
    const val FRIEND_REQUEST_EXISTS = "FRIEND_REQUEST_EXISTS"

    /** 받은(취소할 때는 보낸) 요청이 아니거나 이미 처리했어요 (404) */
    const val FRIEND_REQUEST_NOT_FOUND = "FRIEND_REQUEST_NOT_FOUND"

    /** 친구가 아니에요. 차단을 풀 때는 차단한 사람이 아니에요 (404) */
    const val FRIEND_NOT_FOUND = "FRIEND_NOT_FOUND"
}
