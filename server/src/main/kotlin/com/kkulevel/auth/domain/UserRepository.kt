package com.kkulevel.auth.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.OffsetDateTime

interface UserRepository : JpaRepository<User, Long> {
    fun findByLoginTypeAndProviderSub(
        loginType: LoginType,
        providerSub: String,
    ): User?

    /**
     * 처음 보는 소셜 계정을 만들어요. 만들었으면 1, 같은 계정이 이미 있으면 0이에요.
     * 같은 계정으로 첫 로그인이 동시에 와도 UQ 위반 없이 한 행만 생겨요 (#140).
     * 위반으로 끝나면 PostgreSQL이 트랜잭션을 abort 상태로 둬서 그 뒤에 다시 조회할 수 없어요.
     */
    @Modifying
    @Query(
        value = """
            INSERT INTO users (login_type, provider_sub, created_at)
            VALUES (:loginType, :providerSub, :createdAt)
            ON CONFLICT (login_type, provider_sub) DO NOTHING
        """,
        nativeQuery = true,
    )
    fun insertSocialIfAbsent(
        @Param("loginType") loginType: String,
        @Param("providerSub") providerSub: String,
        @Param("createdAt") createdAt: OffsetDateTime,
    ): Int

    // 이메일 계정 로그인 전용이에요. loginType = EMAIL로만 불러서 소셜 계정과 섞이지 않아요.
    fun findByLoginTypeAndEmail( // postedit:allow 이메일 가입 계정 로그인 (login_type=email로 한정)
        loginType: LoginType,
        email: String,
    ): User?

    fun existsByLoginTypeAndEmail( // postedit:allow 이메일 가입 중복 확인 (login_type=email로 한정)
        loginType: LoginType,
        email: String,
    ): Boolean
}
