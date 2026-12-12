package com.kkulevel.auth.service

import com.kkulevel.auth.domain.LoginType
import com.kkulevel.auth.domain.Nickname
import com.kkulevel.auth.domain.OAuthProvider
import com.kkulevel.auth.domain.User
import com.kkulevel.auth.domain.UserRepository
import com.kkulevel.auth.dto.AuthResponse
import com.kkulevel.auth.dto.AuthUserResponse
import com.kkulevel.auth.dto.ChangeEmailRequest
import com.kkulevel.auth.dto.ChangePasswordRequest
import com.kkulevel.auth.dto.LoginRequest
import com.kkulevel.auth.dto.MeResponse
import com.kkulevel.auth.dto.SignupRequest
import com.kkulevel.common.auth.SessionTokenService
import com.kkulevel.common.error.ApiException
import com.kkulevel.common.error.ErrorCode
import com.kkulevel.scale.service.ScaleService
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.OffsetDateTime

/**
 * 로그인과 가입 (01-A, 01-B, 01-C 앞). 성공하면 새 세션을 만들어 `access_token`으로 돌려줘요.
 * 로그인할 때마다 새 세션이라 세션 고정 공격이 통하지 않아요.
 * 이메일 계정의 이메일·비밀번호 변경(12)도 비밀번호를 다루는 여기서 해요.
 */
@Service
@Transactional
class AuthService(
    private val userRepository: UserRepository,
    private val idTokenVerifier: IdTokenVerifier,
    private val sessionTokenService: SessionTokenService,
    private val scaleService: ScaleService,
    private val passwordAttemptLimiter: PasswordAttemptLimiter,
) {
    // bcrypt. 저장 형식에 {bcrypt} 접두사가 붙어서 나중에 알고리즘을 바꿔도 예전 해시를 읽을 수 있어요
    private val passwordEncoder: PasswordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder()

    // 없는 이메일로 로그인해도 비밀번호 비교 시간을 들여서, 응답 시간으로 가입 여부를 알 수 없게 해요
    private val dummyHash: String = checkNotNull(passwordEncoder.encode("dummy-password-for-timing"))

    /** `POST /auth/oauth/{provider}`. 처음 보는 `(provider, sub)`면 계정을 만들어요. */
    fun loginWithOAuth(
        providerValue: String,
        idToken: String,
        nonce: String?,
    ): AuthResponse {
        val provider =
            OAuthProvider.fromOrNull(providerValue)
                ?: throw ApiException(ErrorCode.AUTH_PROVIDER_UNSUPPORTED, "provider $providerValue is not supported")
        val token = idTokenVerifier.verify(provider, idToken, nonce)

        val loginType = provider.loginType
        userRepository.findByLoginTypeAndProviderSub(loginType, token.subject)?.let { return issue(it, isNew = false) }

        // 처음 보는 계정이에요. 같은 계정으로 동시에 첫 로그인해도 한 계정만 생기고 모두 그 계정으로 로그인돼요 (#140)
        val created = userRepository.insertSocialIfAbsent(loginType.value, token.subject, OffsetDateTime.now()) == 1
        val user =
            checkNotNull(userRepository.findByLoginTypeAndProviderSub(loginType, token.subject)) {
                "social user must exist after insert"
            }
        return issue(user, isNew = created)
    }

    /** `POST /auth/signup` (이메일 가입). 닉네임과 약관 동의를 같이 받아요. */
    fun signup(request: SignupRequest): AuthResponse {
        val email = normalize(request.email)
        // PATCH /users/me와 같은 규칙이에요. 앞뒤 공백을 지운 뒤 길이를 봐요
        val nickname = Nickname.normalize(request.nickname) ?: throw ApiException(ErrorCode.INVALID_REQUEST, Nickname.RULE)
        if (userRepository.existsByLoginTypeAndEmail(LoginType.EMAIL, email)) { // postedit:allow 이메일 가입 중복 확인
            throw ApiException(ErrorCode.AUTH_EMAIL_TAKEN)
        }
        val user =
            try {
                userRepository.saveAndFlush(
                    User.email(
                        email = email,
                        passwordHash = checkNotNull(passwordEncoder.encode(request.password)),
                        nickname = nickname,
                        now = OffsetDateTime.now(),
                    ),
                )
            } catch (e: DataIntegrityViolationException) {
                throw ApiException(ErrorCode.AUTH_EMAIL_TAKEN)
            }
        return issue(user, isNew = true)
    }

    /** `POST /auth/login` (이메일 로그인). 이메일이 없든 비밀번호가 틀리든 같은 에러를 줘요. */
    @Transactional(readOnly = true)
    fun login(request: LoginRequest): AuthResponse {
        val user = userRepository.findByLoginTypeAndEmail(LoginType.EMAIL, normalize(request.email)) // postedit:allow 이메일 계정 로그인
        val hash = user?.passwordHash ?: dummyHash
        val matches = passwordEncoder.matches(request.password, hash)
        if (user == null || !matches) throw ApiException(ErrorCode.AUTH_INVALID_CREDENTIALS)
        return issue(user, isNew = false)
    }

    /**
     * `PUT /users/me/email`. 지금 비밀번호를 확인한 뒤 바꿔요. 세션은 그대로예요.
     * 중복 확인은 비밀번호 확인 뒤에 해서, 비밀번호 없이 다른 사람의 가입 여부를 알 수 없게 해요.
     */
    fun changeEmail(
        userId: Long,
        request: ChangeEmailRequest,
    ): MeResponse {
        val user = verifiedEmailUser(userId, request.currentPassword)
        val email = normalize(request.email)
        if (email == user.email) throw ApiException(ErrorCode.INVALID_REQUEST, "email is the same as the current one")
        if (userRepository.existsByLoginTypeAndEmail(LoginType.EMAIL, email)) { // postedit:allow 이메일 변경 중복 확인
            throw ApiException(ErrorCode.AUTH_EMAIL_TAKEN)
        }
        user.changeEmail(email)
        try {
            // 같은 이메일로 동시에 바꾸거나 가입하면 여기서 UQ 위반이 나요
            userRepository.flush()
        } catch (e: DataIntegrityViolationException) {
            throw ApiException(ErrorCode.AUTH_EMAIL_TAKEN)
        }
        return MeResponse.of(user, onboarded = scaleService.hasScale(user.id))
    }

    /**
     * `PUT /users/me/password`. 지금과 같은 비밀번호면 400이에요.
     * 바꾼 게 커밋되면 [currentSessionId]만 남기고 이 사용자의 다른 세션을 모두 지워요.
     */
    fun changePassword(
        userId: Long,
        currentSessionId: String,
        request: ChangePasswordRequest,
    ) {
        val user = verifiedEmailUser(userId, request.currentPassword)
        if (request.newPassword == request.currentPassword) {
            throw ApiException(ErrorCode.INVALID_REQUEST, "new password is the same as the current one")
        }
        user.changePasswordHash(checkNotNull(passwordEncoder.encode(request.newPassword)))
        // 롤백되면 세션을 지우지 않게 커밋 뒤에 지워요. 세션 저장소는 자기 트랜잭션(REQUIRES_NEW)으로 지워요.
        // 지우다 실패하면 비밀번호는 이미 바뀌었어도 500으로 알려서, 다른 세션이 남은 채 성공으로 보이지 않게 해요
        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() = sessionTokenService.revokeOthers(userId, currentSessionId)
            },
        )
    }

    // 소셜 계정이면 403, 지금 비밀번호가 틀리면 400이에요. 로그인한 상태라 401은 쓰지 않아요.
    // 계정별로 너무 많이 틀려 잠겼으면 비밀번호를 확인하지 않고 429예요 (#315).
    // 행을 잠가서 읽어요. 동시에 온 이메일·비밀번호 변경이나 탈퇴를 덮어쓰지 않고, 앞의 것이 끝난 뒤 그 결과를 보고 판단해요
    private fun verifiedEmailUser(
        userId: Long,
        currentPassword: String,
    ): User {
        val user =
            userRepository.findByIdForUpdate(userId)?.takeUnless { it.isDeleted }
                ?: throw ApiException(ErrorCode.UNAUTHORIZED, "user is not active")
        if (user.loginType != LoginType.EMAIL) throw ApiException(ErrorCode.AUTH_NOT_EMAIL_ACCOUNT)
        passwordAttemptLimiter.checkNotLocked(user.id)
        val hash = checkNotNull(user.passwordHash) { "email account must have a password" }
        if (!passwordEncoder.matches(currentPassword, hash)) {
            passwordAttemptLimiter.recordFailure(user.id)
            throw ApiException(ErrorCode.AUTH_WRONG_PASSWORD)
        }
        passwordAttemptLimiter.reset(user.id)
        return user
    }

    private fun issue(
        user: User,
        isNew: Boolean,
    ): AuthResponse =
        AuthResponse(
            accessToken = sessionTokenService.issue(user.id),
            user =
                AuthUserResponse(
                    id = user.id,
                    nickname = user.nickname,
                    onboarded = scaleService.hasScale(user.id),
                    isNew = isNew,
                ),
        )

    private fun normalize(email: String): String = email.trim().lowercase()
}
