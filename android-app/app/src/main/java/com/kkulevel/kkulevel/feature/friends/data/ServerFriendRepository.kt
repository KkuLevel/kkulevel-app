package com.kkulevel.kkulevel.feature.friends.data

import com.kkulevel.kkulevel.core.network.kkuApiCall

/** 서버 친구 API예요. 실패는 서버의 에러 코드를 담은 `KkuApiException`으로 바꿔요 */
class ServerFriendRepository(
    private val api: FriendApi,
) : FriendRepository {
    override suspend fun getFriends(): FriendsResponse = kkuApiCall { api.friends() }

    override suspend fun getRequests(): FriendRequestsResponse = kkuApiCall { api.requests() }

    override suspend fun getSentRequests(): List<SentFriendRequest> = kkuApiCall { api.sentRequests() }.items

    override suspend fun getBlockedUsers(): List<BlockedUser> = kkuApiCall { api.blocks() }.items

    override suspend fun getMyFriendCode(): FriendCodeResponse = kkuApiCall { api.myFriendCode() }

    override suspend fun addFriend(request: AddFriendRequest): AddFriendResponse = kkuApiCall { api.add(request) }

    override suspend fun acceptRequest(requestId: Long) = kkuApiCall { api.accept(requestId) }

    override suspend fun declineRequest(requestId: Long) = kkuApiCall { api.decline(requestId) }

    override suspend fun deleteFriend(userId: Long) = kkuApiCall { api.delete(userId) }

    override suspend fun blockFriend(userId: Long) = kkuApiCall { api.block(userId) }

    override suspend fun cancelRequest(requestId: Long) = kkuApiCall { api.cancel(requestId) }

    override suspend fun unblock(userId: Long) = kkuApiCall { api.unblock(userId) }
}
