package com.kkulevel.kkulevel.feature.friends

import com.kkulevel.kkulevel.feature.friends.data.AddFriendRequest
import com.kkulevel.kkulevel.feature.friends.data.AddFriendResponse
import com.kkulevel.kkulevel.feature.friends.data.FakeFriendRepository
import com.kkulevel.kkulevel.feature.friends.data.FriendCodeResponse
import com.kkulevel.kkulevel.feature.friends.data.FriendRepository
import com.kkulevel.kkulevel.feature.friends.data.FriendRequestsResponse
import com.kkulevel.kkulevel.feature.friends.data.FriendsResponse
import kotlinx.coroutines.CompletableDeferred
import java.io.IOException

/** 실패와 지연을 켜고 끌 수 있는 테스트용 저장소예요. 나머지는 가짜 저장소에 맡겨요 */
class TestFriendRepository(
    private val delegate: FakeFriendRepository = FakeFriendRepository(),
) : FriendRepository by delegate {
    var failLoad = false
    var failMutation = false
    var failAdd = false
    var failCode = false

    /** 값이 있으면 내 코드를 이 값으로 줘요. 요청 시점에 읽어서 늦게 끝나는 옛 응답을 흉내 낼 수 있어요 */
    var codeOverride: String? = null

    /** 값이 있으면 다음 내 코드 요청 한 번이 이 신호가 올 때까지 멈춰요 */
    var codeGate: CompletableDeferred<Unit>? = null

    /** 값이 있으면 변경 요청이 이 신호가 올 때까지 멈춰요 */
    var gate: CompletableDeferred<Unit>? = null
    var addCalls = 0
    var acceptCalls = 0

    override suspend fun getFriends(): FriendsResponse {
        if (failLoad) throw IOException("load")
        return delegate.getFriends()
    }

    override suspend fun getRequests(): FriendRequestsResponse {
        if (failLoad) throw IOException("load")
        return delegate.getRequests()
    }

    override suspend fun getMyFriendCode(): FriendCodeResponse {
        val code = codeOverride
        val gate = codeGate
        codeGate = null
        gate?.await()
        if (failCode) throw IOException("code")
        return code?.let(::FriendCodeResponse) ?: delegate.getMyFriendCode()
    }

    override suspend fun addFriend(request: AddFriendRequest): AddFriendResponse {
        addCalls++
        gate?.await()
        if (failAdd) throw IOException("add")
        return delegate.addFriend(request)
    }

    override suspend fun acceptRequest(requestId: Long) {
        acceptCalls++
        gate?.await()
        if (failMutation) throw IOException("mutation")
        delegate.acceptRequest(requestId)
    }

    override suspend fun deleteFriend(userId: Long) {
        if (failMutation) throw IOException("mutation")
        delegate.deleteFriend(userId)
    }
}
