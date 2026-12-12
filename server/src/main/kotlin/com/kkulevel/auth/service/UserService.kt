package com.kkulevel.auth.service

import com.kkulevel.auth.domain.FriendCode
import com.kkulevel.auth.domain.Nickname
import com.kkulevel.auth.domain.User
import com.kkulevel.auth.domain.UserRepository
import com.kkulevel.auth.dto.ActiveUser
import com.kkulevel.auth.dto.MeResponse
import com.kkulevel.auth.dto.UpdateMeRequest
import com.kkulevel.common.auth.SessionTokenService
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.common.event.UserWithdrawnEvent
import com.kkulevel.scale.service.ScaleService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.OffsetDateTime

/** 내 정보 (`/users/me`). 항상 `@LoginUser`로 받은 내 id로만 다뤄요. */
@Service
@Transactional
class UserService(
    private val userRepository: UserRepository,
    private val sessionTokenService: SessionTokenService,
    private val scaleService: ScaleService,
    private val eventPublisher: ApplicationEventPublisher,
    transactionManager: PlatformTransactionManager,
    // 테스트에서 겹치는 코드를 만들려고 바꿔 끼워요
    private val newFriendCode: () -> String = { FriendCode.generate() },
) {
    private val transaction = TransactionTemplate(transactionManager)

    @Transactional(readOnly = true)
    fun me(userId: Long): MeResponse = toResponse(activeUser(userId))

    /** 보낸 필드만 바꿔요. 닉네임은 앞뒤 공백을 지운 뒤 2~10자여야 해요. */
    fun update(
        userId: Long,
        request: UpdateMeRequest,
    ): MeResponse {
        val user = activeUser(userId)
        request.nickname?.let { raw ->
            user.changeNickname(Nickname.normalize(raw) ?: throw ApiException(ErrorCode.INVALID_REQUEST, Nickname.RULE))
        }
        request.profileImagePath?.let(user::changeProfileImagePath)
        if (request.termsAgreed == true) user.agreeTerms(OffsetDateTime.now())
        return toResponse(user)
    }

    /**
     * 다른 기능이 참여자 닉네임을 한 번에 받을 때 써요 (internal-api §7, appointment의 참여자 목록과 지난 약속의 other_nicknames).
     * 초대 미리보기에는 참여자 목록이 없어서 쓰지 않아요.
     * - 닉네임이 없는 사용자(소셜로 가입하고 01-C 전)는 결과에서 빠져요.
     * - 탈퇴한 사용자는 닉네임을 남겨 두므로 결과에 들어가요. 지난 약속 기록에 보여요.
     * - 없는 id와 중복 id는 무시해요. 빈 입력이면 빈 Map이에요.
     */
    @Transactional(readOnly = true)
    fun findNicknames(userIds: Collection<Long>): Map<Long, String> {
        if (userIds.isEmpty()) return emptyMap()
        return userRepository
            .findAllById(userIds.toSet())
            .mapNotNull { user -> user.nickname?.let { user.id to it } }
            .toMap()
    }

    /**
     * 탈퇴하지 않은 사용자의 id와 닉네임이에요. friend가 목록에서 탈퇴한 사람을 뺄 때 써요 (internal-api §8).
     * [findNicknames]와 달리 탈퇴한 사용자는 빠지고, 닉네임이 없는 사용자는 닉네임이 null로 들어가요.
     * 없는 id와 중복 id는 무시해요. 빈 입력이면 빈 목록이에요.
     */
    @Transactional(readOnly = true)
    fun findActiveUsers(userIds: Collection<Long>): List<ActiveUser> {
        if (userIds.isEmpty()) return emptyList()
        return userRepository
            .findAllByIdInAndDeletedAtIsNull(userIds.toSet())
            .map { ActiveUser(it.id, it.nickname) }
    }

    /**
     * 주어진 id 중 탈퇴한 사용자(`users` 행이 있고 `deleted_at`이 있음)의 id예요. photo가 지워도 되는 사진 폴더를 고를 때 써요 (internal-api §8·§9).
     * 탈퇴는 되돌릴 수 없어서, 여기 들어간 id는 앞으로도 탈퇴한 사용자예요. 없는 id와 탈퇴하지 않은 id는 빠지고, 빈 입력이면 빈 Set이에요.
     */
    @Transactional(readOnly = true)
    fun findWithdrawnUserIds(userIds: Collection<Long>): Set<Long> {
        if (userIds.isEmpty()) return emptySet()
        return userRepository.findWithdrawnIds(userIds.toSet()).toSet()
    }

    /** 친구 코드로 탈퇴하지 않은 사용자를 찾아요. 앞뒤 공백은 무시하고 대소문자는 구분하지 않아요. 없으면 null이에요. */
    @Transactional(readOnly = true)
    fun findActiveByFriendCode(rawCode: String): ActiveUser? =
        userRepository.findByFriendCodeAndDeletedAtIsNull(FriendCode.normalize(rawCode))?.let { ActiveUser(it.id, it.nickname) }

    /**
     * 내 친구 코드를 돌려줘요. 없으면 처음 한 번 만들어 채우고, 그 뒤로는 바뀌지 않아요.
     * 사용자 행이 없으면 다시 하지 않고 [IllegalStateException]으로 바로 실패해요.
     *
     * 겹치는 코드는 UQ 위반이 나서 그 시도의 트랜잭션만 롤백하고 새 코드로 다시 해요. 위반이 호출한 쪽 트랜잭션을
     * 망가뜨리지 않도록 이 메서드는 호출한 쪽 트랜잭션을 잠시 멈추고 시도마다 새 트랜잭션을 열어요.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun getOrAssignFriendCode(userId: Long): String {
        userRepository.findFriendCode(userId)?.let { return it }
        var collision: DataIntegrityViolationException? = null
        repeat(FRIEND_CODE_ATTEMPTS) {
            try {
                transaction.executeWithoutResult { userRepository.assignFriendCode(userId, newFriendCode()) }
            } catch (e: DataIntegrityViolationException) {
                collision = e
                return@repeat
            }
            // 같은 사람이 동시에 조회해서 다른 요청이 먼저 채웠어도 채워진 값을 돌려줘요
            // 그래도 없으면 사용자 행이 없는 거라 다시 해도 소용없어요
            return userRepository.findFriendCode(userId)
                ?: throw IllegalStateException("user $userId not found while assigning a friend code")
        }
        throw IllegalStateException("could not assign a friend code to user $userId", collision)
    }

    /**
     * 탈퇴해요. 이 사용자의 모든 세션을 지워서 다른 기기에서도 바로 로그아웃돼요.
     * 같은 트랜잭션에서 [UserWithdrawnEvent]를 발행해서 friend·notify·photo가 그 사용자의 행을 지워요 (internal-api §9).
     * 세션은 정리가 끝난 뒤에 지워요. 리스너가 실패해서 탈퇴가 롤백되면 세션도 남아서 다시 시도할 수 있어요.
     */
    fun withdraw(userId: Long) {
        activeUser(userId).withdraw(OffsetDateTime.now())
        eventPublisher.publishEvent(UserWithdrawnEvent(userId))
        sessionTokenService.revokeAll(userId)
    }

    // 세션은 있는데 사용자가 없거나 탈퇴했으면 로그인하지 않은 것으로 봐요
    private fun activeUser(userId: Long): User =
        userRepository.findByIdOrNull(userId)?.takeUnless { it.isDeleted }
            ?: throw ApiException(ErrorCode.UNAUTHORIZED, "user is not active")

    private fun toResponse(user: User) = MeResponse.of(user, onboarded = scaleService.hasScale(user.id))

    private companion object {
        const val FRIEND_CODE_ATTEMPTS = 5
    }
}
