package com.kkulevel.auth.domain

import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {
    fun findByLoginTypeAndProviderSub(
        loginType: LoginType,
        providerSub: String,
    ): User?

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
