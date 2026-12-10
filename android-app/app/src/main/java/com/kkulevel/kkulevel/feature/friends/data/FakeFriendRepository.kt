package com.kkulevel.kkulevel.feature.friends.data

import kotlinx.coroutines.delay

/**
 * 메모리에만 있는 가짜 저장소예요. 앱을 다시 켜면 처음 상태로 돌아가요.
 * 아는 친구 코드는 [DIRECTORY]에 있어요. 예: KKU2048은 바로 친구가 돼요.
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

    override suspend fun addFriend(request: AddFriendRequest) {
        wait()
        val code = request.friendCode.trim().uppercase()
        if (code == MY_CODE) throw FriendApiException(400, FriendApiException.CANNOT_ADD_SELF)
        synchronized(this) {
            val person = DIRECTORY[code]
            // 차단한 사람은 없는 코드처럼 보여요
            if (person == null || person.userId in blocked) {
                throw FriendApiException(404, FriendApiException.FRIEND_CODE_NOT_FOUND)
            }
            if (friends.any { it.userId == person.userId }) {
                throw FriendApiException(409, FriendApiException.ALREADY_FRIEND)
            }
            requests.removeAll { it.userId == person.userId }
            friends += Friend(person.userId, person.nickname, 0)
        }
    }

    override suspend fun acceptRequest(requestId: Long) {
        wait()
        synchronized(this) {
            val request = requests.firstOrNull { it.requestId == requestId } ?: return
            requests.remove(request)
            friends += Friend(request.userId, request.nickname, 0)
        }
    }

    override suspend fun declineRequest(requestId: Long) {
        wait()
        synchronized(this) { requests.removeAll { it.requestId == requestId } }
    }

    override suspend fun deleteFriend(userId: Long) {
        wait()
        synchronized(this) { friends.removeAll { it.userId == userId } }
    }

    override suspend fun blockFriend(userId: Long) {
        wait()
        synchronized(this) {
            blocked += userId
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

    private companion object {
        const val MY_CODE = "KKU0001"

        val DIRECTORY =
            mapOf(
                "KKU1001" to Person(11, "지훈"),
                "KKU1002" to Person(12, "민지"),
                "KKU1003" to Person(13, "서연"),
                "KKU1004" to Person(14, "도윤"),
                "KKU1005" to Person(15, "하린"),
                "KKU2048" to Person(20, "연우"),
                "KKU3090" to Person(21, "수아"),
            )
    }
}
