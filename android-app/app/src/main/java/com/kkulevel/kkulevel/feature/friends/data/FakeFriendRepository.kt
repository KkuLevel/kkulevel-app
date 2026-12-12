package com.kkulevel.kkulevel.feature.friends.data

import com.kkulevel.kkulevel.core.network.KkuApiException
import kotlinx.coroutines.delay

/**
 * 메모리에만 있는 가짜 저장소예요. 앱을 다시 켜면 처음 상태로 돌아가요.
 * 서버처럼 코드로 추가하면 요청만 가요. 아는 친구 코드는 [DIRECTORY]에 있고,
 * 데모용으로 [AUTO_ACCEPT]의 사람은 요청을 바로 수락한 것처럼 `accepted`로 답하고 친구 목록에 넣어요.
 */
class FakeFriendRepository(
    private val latencyMillis: Long = 0,
) : FriendRepository {
    private data class Person(val userId: Long, val nickname: String)

    private val friends =
        mutableListOf(
            Friend(12, "민지", 5),
            Friend(13, "서연", 3),
            Friend(14, "도윤", 1),
            Friend(15, "하린", 0),
        )
    private val requests = mutableListOf(FriendRequest(1, 11, "지훈", "2026-12-09T10:00:00+09:00"))

    /** 내가 보낸 요청을 받은 사람 */
    private val sent = mutableSetOf<Long>()
    private val blocked = mutableSetOf<Long>()
    private var nextRequestId = 2L

    override suspend fun getFriends(): FriendsResponse {
        wait()
        return synchronized(this) { FriendsResponse(friends.toList()) }
    }

    override suspend fun getRequests(): FriendRequestsResponse {
        wait()
        return synchronized(this) { FriendRequestsResponse(requests.toList()) }
    }

    override suspend fun getMyFriendCode(): FriendCodeResponse {
        wait()
        return FriendCodeResponse(MY_CODE)
    }

    override suspend fun addFriend(request: AddFriendRequest): AddFriendResponse {
        wait()
        val code = request.friendCode.trim().uppercase()
        if (code == MY_CODE) throw apiError(400, FriendErrorCodes.CANNOT_ADD_SELF)
        return synchronized(this) {
            val person = DIRECTORY[code]
            // 차단한 사이는 없는 코드처럼 보여요
            if (person == null || person.userId in blocked) throw apiError(404, FriendErrorCodes.FRIEND_CODE_NOT_FOUND)
            if (friends.any { it.userId == person.userId }) throw apiError(409, FriendErrorCodes.ALREADY_FRIEND)
            if (person.userId in sent) throw apiError(409, FriendErrorCodes.FRIEND_REQUEST_EXISTS)
            // 상대가 먼저 보낸 요청이 있으면 서버처럼 그 요청을 수락해요
            val incoming = requests.firstOrNull { it.userId == person.userId }
            if (incoming != null || code in AUTO_ACCEPT) {
                requests.removeAll { it.userId == person.userId }
                friends += Friend(person.userId, person.nickname, 0)
                AddFriendResponse(AddFriendResponse.ACCEPTED)
            } else {
                sent += person.userId
                AddFriendResponse(AddFriendResponse.PENDING)
            }
        }
    }

    override suspend fun acceptRequest(requestId: Long) {
        wait()
        synchronized(this) {
            val request = requests.firstOrNull { it.requestId == requestId }
                ?: throw apiError(404, FriendErrorCodes.FRIEND_REQUEST_NOT_FOUND)
            requests.remove(request)
            friends += Friend(request.userId, request.nickname, 0)
        }
    }

    override suspend fun declineRequest(requestId: Long) {
        wait()
        synchronized(this) {
            if (!requests.removeAll { it.requestId == requestId }) throw apiError(404, FriendErrorCodes.FRIEND_REQUEST_NOT_FOUND)
        }
    }

    override suspend fun deleteFriend(userId: Long) {
        wait()
        synchronized(this) {
            if (!friends.removeAll { it.userId == userId }) throw apiError(404, FriendErrorCodes.FRIEND_NOT_FOUND)
        }
    }

    override suspend fun blockFriend(userId: Long) {
        wait()
        synchronized(this) {
            blocked += userId
            sent -= userId
            friends.removeAll { it.userId == userId }
            requests.removeAll { it.userId == userId }
        }
    }

    /** 데모용으로 받은 요청을 하나 더 만들어요. 화면은 쓰지 않아요 */
    internal fun addIncomingRequest(userId: Long, nickname: String) {
        synchronized(this) {
            requests += FriendRequest(nextRequestId++, userId, nickname, "2026-12-10T09:00:00+09:00")
        }
    }

    private suspend fun wait() {
        if (latencyMillis > 0) delay(latencyMillis)
    }

    private fun apiError(status: Int, code: String) = KkuApiException(code, status)

    private companion object {
        /** 서버처럼 0·O·1·I 없이 8자리예요 */
        const val MY_CODE = "KKUMEABC"

        val DIRECTORY =
            mapOf(
                "JHUN2345" to Person(11, "지훈"),
                "MINJ2345" to Person(12, "민지"),
                "SEYN2345" to Person(13, "서연"),
                "DYUN2345" to Person(14, "도윤"),
                "HRNA2345" to Person(15, "하린"),
                "YNWU2048" to Person(20, "연우"),
                "SUAH3456" to Person(21, "수아"),
            )

        /** 요청을 보내면 상대가 바로 수락한 것처럼 친구가 되는 데모 코드예요. 서버에는 없는 동작이에요 */
        val AUTO_ACCEPT = setOf("YNWU2048")
    }
}
