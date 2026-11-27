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
        fun social(
            loginType: LoginType,
            providerSub: String,
            now: OffsetDateTime,
        ) = User(
            loginType = loginType,
            providerSub = providerSub,
            email = null,
            passwordHash = null,
            nickname = null,
            termsAgreedAt = null,
            createdAt = now,
        )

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
