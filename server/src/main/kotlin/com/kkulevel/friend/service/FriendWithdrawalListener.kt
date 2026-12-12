package com.kkulevel.friend.service

import com.kkulevel.common.event.UserWithdrawnEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

/** 탈퇴한 사람의 친구 관계·요청·차단 행을 탈퇴 트랜잭션 안에서 지워요 (internal-api §9). */
@Component
class FriendWithdrawalListener(
    private val friendService: FriendService,
) {
    @EventListener
    fun onUserWithdrawn(event: UserWithdrawnEvent) = friendService.deleteAllOf(event.userId)
}
