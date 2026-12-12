package com.kkulevel.friend.service

import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.auth.service.UserService
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.friend.domain.Friendship
import com.kkulevel.friend.domain.FriendshipRepository
import com.kkulevel.friend.domain.FriendshipStatus
import com.kkulevel.friend.dto.AddFriendResponse
import com.kkulevel.friend.dto.BlockedUserResponse
import com.kkulevel.friend.dto.FriendRequestResponse
import com.kkulevel.friend.dto.FriendResponse
import com.kkulevel.friend.dto.SentFriendRequestResponse
import com.kkulevel.notify.dto.NotificationContent
import com.kkulevel.notify.service.NotifyService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/**
 * 친구 요청·수락·거절·취소·삭제·차단·차단 해제 (09). 두 사람 사이의 관계는 `friendships` 행 하나예요.
 * 차단당한 사람이 친구 코드로 요청하면 없는 코드와 똑같이 답해서 차단 사실이 드러나지 않게 해요.
 */
@Service
@Transactional(readOnly = true)
class FriendService(
    private val friendshipRepository: FriendshipRepository,
    private val userService: UserService,
    private val appointmentService: AppointmentService,
    private val notifyService: NotifyService,
) {
    /** 내 친구 코드. 처음 조회할 때 auth가 만들어 채워요. 읽기 전용 트랜잭션에 묶이지 않게 트랜잭션 없이 불러요 */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun getMyFriendCode(userId: Long): String = userService.getOrAssignFriendCode(userId)

    /**
     * 친구 코드로 요청을 보내요. 상대가 나에게 먼저 보낸 요청이 있으면 그 요청을 수락해서 바로 친구가 돼요.
     * 새 요청(pending)을 만들었을 때만 받는 사람에게 친구 요청 알림을 보내요. 푸시는 커밋 뒤에 나가요 (internal-api §3).
     * 24시간 안에 같은 사람에게 이미 보냈으면 notify가 건너뛰어요 (정책서 N-14).
     */
    @Transactional
    fun request(
        userId: Long,
        rawCode: String,
    ): AddFriendResponse {
        val targetId = userService.findActiveByFriendCode(rawCode)?.id ?: throw codeNotFound()
        if (targetId == userId) throw ApiException(ErrorCode.CANNOT_ADD_SELF)

        val existing = lockOrInsert(userId, targetId, FriendshipStatus.PENDING)
        if (existing == null) {
            val nickname = userService.findActiveUsers(listOf(userId)).firstOrNull()?.nickname
            notifyService.send(listOf(targetId), null, NotificationContent.FriendRequest(userId, nickname))
            return AddFriendResponse(FriendshipStatus.PENDING)
        }
        return when (existing.status) {
            FriendshipStatus.BLOCKED -> {
                throw codeNotFound()
            }

            FriendshipStatus.ACCEPTED -> {
                throw ApiException(ErrorCode.ALREADY_FRIEND)
            }

            FriendshipStatus.PENDING -> {
                if (existing.userId == userId) throw ApiException(ErrorCode.FRIEND_REQUEST_EXISTS)
                existing.accept()
                AddFriendResponse(FriendshipStatus.ACCEPTED)
            }
        }
    }

    /** 친구 목록. 탈퇴한 사람은 빠지고 닉네임 순이에요 */
    fun getFriends(userId: Long): List<FriendResponse> {
        val friendIds = friendshipRepository.findAllInvolving(userId, FriendshipStatus.ACCEPTED).map { it.otherThan(userId) }
        if (friendIds.isEmpty()) return emptyList()
        val counts = appointmentService.countSharedAppointments(userId, friendIds)
        return userService
            .findActiveUsers(friendIds)
            .map { FriendResponse(it.id, it.nickname.orEmpty(), counts[it.id] ?: 0) }
            .sortedWith(compareBy<FriendResponse> { it.nickname }.thenBy { it.userId })
    }

    /** 받은 요청 목록. 최근 요청이 먼저고, 탈퇴한 사람의 요청은 빠져요 */
    fun getReceivedRequests(userId: Long): List<FriendRequestResponse> {
        val requests = friendshipRepository.findAllByFriendIdAndStatusOrderByCreatedAtDescIdDesc(userId, FriendshipStatus.PENDING)
        if (requests.isEmpty()) return emptyList()
        val users = userService.findActiveUsers(requests.map { it.userId }).associateBy { it.id }
        return requests.mapNotNull { request ->
            users[request.userId]?.let { FriendRequestResponse(request.id, it.id, it.nickname.orEmpty(), request.createdAt) }
        }
    }

    /** 보낸 요청 목록. 아직 답을 받지 않은 요청만 최근 순이고, 받는 사람이 탈퇴했으면 빠져요 */
    fun getSentRequests(userId: Long): List<SentFriendRequestResponse> {
        val requests = friendshipRepository.findAllByUserIdAndStatusOrderByCreatedAtDescIdDesc(userId, FriendshipStatus.PENDING)
        if (requests.isEmpty()) return emptyList()
        val users = userService.findActiveUsers(requests.map { it.friendId }).associateBy { it.id }
        return requests.mapNotNull { request ->
            users[request.friendId]?.let { SentFriendRequestResponse(request.id, it.id, it.nickname.orEmpty(), request.createdAt) }
        }
    }

    /** 내가 차단한 사람 목록. 최근에 차단한 사람이 먼저고, 나를 차단한 사람과 탈퇴한 사람은 빠져요 */
    fun getBlockedUsers(userId: Long): List<BlockedUserResponse> {
        val blocks = friendshipRepository.findAllByUserIdAndStatusOrderByCreatedAtDescIdDesc(userId, FriendshipStatus.BLOCKED)
        if (blocks.isEmpty()) return emptyList()
        val users = userService.findActiveUsers(blocks.map { it.friendId }).associateBy { it.id }
        return blocks.mapNotNull { block ->
            users[block.friendId]?.let { BlockedUserResponse(it.id, it.nickname.orEmpty(), block.createdAt) }
        }
    }

    /** 받은 사람만 수락할 수 있어요. 아니면 없는 요청처럼 404예요 */
    @Transactional
    fun accept(
        userId: Long,
        requestId: Long,
    ) {
        getReceivedRequest(userId, requestId).accept()
    }

    @Transactional
    fun decline(
        userId: Long,
        requestId: Long,
    ) {
        friendshipRepository.delete(getReceivedRequest(userId, requestId))
    }

    /** 보낸 사람만 취소할 수 있어요. 요청이 지워져서 받은 사람의 목록에서도 사라져요. 아니거나 이미 처리됐으면 404예요 */
    @Transactional
    fun cancel(
        userId: Long,
        requestId: Long,
    ) {
        val request =
            friendshipRepository
                .findByIdForUpdate(requestId)
                ?.takeIf { it.userId == userId && it.status == FriendshipStatus.PENDING }
                ?: throw requestNotFound(requestId)
        friendshipRepository.delete(request)
    }

    /** 두 사람 모두의 목록에서 사라져요. 친구 코드로 다시 요청할 수 있어요 */
    @Transactional
    fun delete(
        userId: Long,
        friendId: Long,
    ) {
        val friendship =
            friendshipRepository.findPairForUpdate(userId, friendId)?.takeIf { it.status == FriendshipStatus.ACCEPTED }
                ?: throw ApiException(ErrorCode.FRIEND_NOT_FOUND, "user $friendId is not a friend")
        friendshipRepository.delete(friendship)
    }

    /**
     * 친구 관계나 둘 사이의 요청(어느 방향이든)을 없애고 차단해요. 차단당한 사람은 내 코드로 요청할 수 없어요.
     * 친구도 요청 중도 아니면 404예요. 내가 이미 차단했으면 그대로 두고, 상대가 나를 차단했으면 관계가 없는 것처럼 404예요.
     */
    @Transactional
    fun block(
        userId: Long,
        targetId: Long,
    ) {
        if (targetId == userId) throw ApiException(ErrorCode.INVALID_REQUEST, "cannot block yourself")
        val existing =
            friendshipRepository.findPairForUpdate(userId, targetId)
                ?: throw ApiException(ErrorCode.FRIEND_NOT_FOUND, "no friendship or request with user $targetId")
        when {
            existing.status != FriendshipStatus.BLOCKED -> existing.blockBy(userId, OffsetDateTime.now())
            existing.userId != userId -> throw ApiException(ErrorCode.FRIEND_NOT_FOUND, "no friendship or request with user $targetId")
        }
    }

    /**
     * 내가 건 차단을 풀어요. 행을 지워서 친구 관계는 돌아오지 않고, 다시 친구가 되려면 새로 요청해요.
     * 내가 차단하지 않았으면(상대가 나를 차단한 경우 포함) 관계가 없는 것처럼 404예요.
     */
    @Transactional
    fun unblock(
        userId: Long,
        targetId: Long,
    ) {
        val block =
            friendshipRepository
                .findPairForUpdate(userId, targetId)
                ?.takeIf { it.status == FriendshipStatus.BLOCKED && it.userId == userId }
                ?: throw ApiException(ErrorCode.FRIEND_NOT_FOUND, "user $targetId is not blocked")
        friendshipRepository.delete(block)
    }

    /** 탈퇴한 사용자의 관계를 방향과 상태에 관계없이 모두 지워요. 탈퇴 트랜잭션 안에서 불러요 */
    @Transactional
    fun deleteAllOf(userId: Long) {
        friendshipRepository.deleteAllInvolving(userId)
    }

    private fun getReceivedRequest(
        userId: Long,
        requestId: Long,
    ): Friendship =
        friendshipRepository
            .findByIdForUpdate(requestId)
            ?.takeIf { it.friendId == userId && it.status == FriendshipStatus.PENDING }
            ?: throw requestNotFound(requestId)

    /**
     * 두 사람 사이의 행을 잠가서 돌려줘요. 행이 없으면 [status]로 새로 넣고 null을 돌려줘요.
     * 동시에 다른 요청이 먼저 넣었으면 그 행을 다시 읽어요.
     */
    private fun lockOrInsert(
        userId: Long,
        targetId: Long,
        status: FriendshipStatus,
    ): Friendship? {
        repeat(ATTEMPTS) {
            friendshipRepository.findPairForUpdate(userId, targetId)?.let { return it }
            if (friendshipRepository.insertIfAbsent(userId, targetId, status.value, OffsetDateTime.now()) == 1) return null
        }
        throw IllegalStateException("friendship between $userId and $targetId keeps changing")
    }

    private fun codeNotFound() = ApiException(ErrorCode.FRIEND_CODE_NOT_FOUND)

    private fun requestNotFound(requestId: Long) = ApiException(ErrorCode.FRIEND_REQUEST_NOT_FOUND, "friend request $requestId not found")

    private companion object {
        const val ATTEMPTS = 3
    }
}
