package com.kkulevel.auth.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/** 사용자. 소셜 계정은 `(loginType, providerSub)`, 이메일 계정은 `email`로 찾아요. */
@Entity
@Table(name = "users")
class User(
    @Column(nullable = false)
    val loginType: LoginType,
    var providerSub: String?,
    var email: String?,
    var passwordHash: String?,
    var nickname: String?,
    var termsAgreedAt: OffsetDateTime?,
    @Column(nullable = false)
    val createdAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    var profileImagePath: String? = null

    /**
     * 친구 코드. 처음 조회할 때 [UserRepository.assignFriendCode]로만 채워요.
     * 읽기 전용이라 사용자 행을 UPDATE해도 채워진 코드를 null로 덮지 않아요.
     */
    @Column(insertable = false, updatable = false)
    val friendCode: String? = null

    var deletedAt: OffsetDateTime? = null

    val isDeleted: Boolean get() = deletedAt != null

    fun changeNickname(nickname: String) {
        this.nickname = nickname
    }

    fun changeProfileImagePath(path: String) {
        this.profileImagePath = path
    }

    /** 처음 동의한 시각만 남겨요. */
    fun agreeTerms(now: OffsetDateTime) {
        if (termsAgreedAt == null) termsAgreedAt = now
    }

    /** 이메일 가입 계정의 로그인 이메일을 바꿔요. 중복은 `uq_users_email`이 막아요. */
    fun changeEmail(email: String) {
        check(loginType == LoginType.EMAIL) { "only email accounts have an email" }
        this.email = email
    }

    fun changePasswordHash(passwordHash: String) {
        check(loginType == LoginType.EMAIL) { "only email accounts have a password" }
        this.passwordHash = passwordHash
    }

    /**
     * 탈퇴해요. 다시 로그인하면 새 계정이 되도록 로그인 식별 정보를 지워요 (auth-contract Q4 제안).
     * 닉네임은 다른 사람의 지난 약속 기록에 남도록 그대로 둬요.
     */
    fun withdraw(now: OffsetDateTime) {
        deletedAt = now
        providerSub = null
        email = null
        passwordHash = null
        profileImagePath = null
    }

    companion object {
        fun email(
            email: String,
            passwordHash: String,
            nickname: String,
            now: OffsetDateTime,
        ) = User(
            loginType = LoginType.EMAIL,
            providerSub = null,
            email = email,
            passwordHash = passwordHash,
            nickname = nickname,
            termsAgreedAt = now,
            createdAt = now,
        )
    }
}
