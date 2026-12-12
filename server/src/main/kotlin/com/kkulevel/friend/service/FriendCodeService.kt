package com.kkulevel.friend.service

import com.kkulevel.friend.domain.FriendCode
import com.kkulevel.friend.domain.FriendLookupRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

/** 내 친구 코드 (`GET /users/me/friend-code`). 처음 조회할 때 만들어 `users.friend_code`에 채워요. */
@Service
class FriendCodeService(
    private val lookupRepository: FriendLookupRepository,
    transactionManager: PlatformTransactionManager,
    // 테스트에서 겹치는 코드를 만들려고 바꿔 끼워요
    private val newCode: () -> String = { FriendCode.generate() },
) {
    private val transaction = TransactionTemplate(transactionManager)

    fun getOrAssign(userId: Long): String {
        lookupRepository.findFriendCode(userId)?.let { return it }
        var collision: DataIntegrityViolationException? = null
        repeat(ATTEMPTS) {
            // 다른 사람과 겹치면 UQ 위반으로 그 트랜잭션만 롤백하고 새 코드로 다시 해요
            try {
                transaction.executeWithoutResult { lookupRepository.assignFriendCode(userId, newCode()) }
            } catch (e: DataIntegrityViolationException) {
                collision = e
                return@repeat
            }
            // 같은 사람이 동시에 조회해서 다른 요청이 먼저 채웠어도 채워진 값을 돌려줘요
            // 그래도 없으면 사용자 행이 없는 거라 다시 해도 소용없어요
            return lookupRepository.findFriendCode(userId)
                ?: throw IllegalStateException("user $userId not found while assigning a friend code")
        }
        throw IllegalStateException("could not assign a friend code to user $userId", collision)
    }

    private companion object {
        const val ATTEMPTS = 5
    }
}
