package com.kkulevel.kkulevel.feature.friends.data

import com.kkulevel.kkulevel.core.network.KkuApiException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FakeFriendRepositoryTest {
    private val repository = FakeFriendRepository()

    @Test
    fun 처음에_보낸_요청_하나와_차단한_사람_둘이_있다() = runTest {
        assertEquals(listOf(22L), repository.getSentRequests().map { it.userId })
        assertEquals(listOf(31L, 30L), repository.getBlockedUsers().map { it.userId })
    }

    @Test
    fun 취소한_요청은_사라지고_다시_취소하면_요청이_없다는_오류다() = runTest {
        val id = repository.getSentRequests().single().requestId
        repository.cancelRequest(id)
        assertTrue(repository.getSentRequests().isEmpty())

        try {
            repository.cancelRequest(id)
            fail("이미 취소한 요청")
        } catch (e: KkuApiException) {
            assertEquals(FriendErrorCodes.FRIEND_REQUEST_NOT_FOUND, e.code)
            assertEquals(404, e.status)
        }
    }

    @Test
    fun 차단하면_목록_맨_위에_오고_보낸_요청도_지운다() = runTest {
        repository.addFriend(AddFriendRequest("SUAH3456"))
        repository.blockFriend(21)

        assertEquals(21L, repository.getBlockedUsers().first().userId)
        assertEquals("수아", repository.getBlockedUsers().first().nickname)
        assertTrue(repository.getSentRequests().none { it.userId == 21L })
    }

    @Test
    fun 차단을_풀면_다시_요청을_보낼_수_있지만_친구로_돌아오지는_않는다() = runTest {
        try {
            repository.addFriend(AddFriendRequest("JUNH2345"))
            fail("차단한 사람의 코드")
        } catch (e: KkuApiException) {
            assertEquals(FriendErrorCodes.FRIEND_CODE_NOT_FOUND, e.code)
        }

        repository.unblock(31)
        assertTrue(repository.getBlockedUsers().none { it.userId == 31L })
        assertTrue(repository.getFriends().items.none { it.userId == 31L })
        assertFalse(repository.addFriend(AddFriendRequest("JUNH2345")).becameFriends)

        // 서버처럼 이미 풀린 사람을 다시 풀면 404예요
        try {
            repository.unblock(31)
            fail("이미 풀린 사람")
        } catch (e: KkuApiException) {
            assertEquals(FriendErrorCodes.FRIEND_NOT_FOUND, e.code)
            assertEquals(404, e.status)
        }
    }

    @Test
    fun 친구를_차단했다_풀어도_친구_목록에는_없다() = runTest {
        repository.blockFriend(12)
        repository.unblock(12)

        assertTrue(repository.getFriends().items.none { it.userId == 12L })
        assertTrue(repository.getBlockedUsers().none { it.userId == 12L })
    }
}
