package com.kkulevel.auth.service

import com.kkulevel.auth.domain.User
import com.kkulevel.auth.domain.UserRepository
import com.kkulevel.auth.dto.MeResponse
import com.kkulevel.auth.dto.UpdateMeRequest
import com.kkulevel.common.auth.SessionTokenService
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.scale.service.ScaleService
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/** 내 정보 (`/users/me`). 항상 `@LoginUser`로 받은 내 id로만 다뤄요. */
@Service
@Transactional
class UserService(
    private val userRepository: UserRepository,
    private val sessionTokenService: SessionTokenService,
    private val scaleService: ScaleService,
) {
    @Transactional(readOnly = true)
    fun me(userId: Long): MeResponse = toResponse(activeUser(userId))

    /** 보낸 필드만 바꿔요. 닉네임은 앞뒤 공백을 지운 뒤 2~10자여야 해요. */
    fun update(
        userId: Long,
        request: UpdateMeRequest,
    ): MeResponse {
        val user = activeUser(userId)
        request.nickname?.let { nickname ->
            val trimmed = nickname.trim()
            if (trimmed.length !in NICKNAME_LENGTH) {
                throw ApiException(ErrorCode.INVALID_REQUEST, "nickname must be 2~10 characters")
            }
            user.changeNickname(trimmed)
        }
        request.profileImagePath?.let(user::changeProfileImagePath)
        if (request.termsAgreed == true) user.agreeTerms(OffsetDateTime.now())
        return toResponse(user)
    }

    /**
     * 다른 기능이 참여자 닉네임을 한 번에 받을 때 써요 (internal-api §7, appointment의 초대 미리보기·지난 약속).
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

    /** 탈퇴해요. 이 사용자의 모든 세션을 지워서 다른 기기에서도 바로 로그아웃돼요. */
    fun withdraw(userId: Long) {
        activeUser(userId).withdraw(OffsetDateTime.now())
        sessionTokenService.revokeAll(userId)
    }

    // 세션은 있는데 사용자가 없거나 탈퇴했으면 로그인하지 않은 것으로 봐요
    private fun activeUser(userId: Long): User =
        userRepository.findByIdOrNull(userId)?.takeUnless { it.isDeleted }
            ?: throw ApiException(ErrorCode.UNAUTHORIZED, "user is not active")

    private fun toResponse(user: User) = MeResponse.of(user, onboarded = scaleService.hasScale(user.id))

    companion object {
        private val NICKNAME_LENGTH = 2..10
    }
}
