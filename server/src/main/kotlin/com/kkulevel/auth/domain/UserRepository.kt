package com.kkulevel.auth.domain

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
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

    /**
     * 사용자 행을 `SELECT ... FOR UPDATE`로 읽어요. 트랜잭션이 끝날 때까지 다른 변경·탈퇴가 기다려요.
     * 엔티티를 저장하면 모든 컬럼을 UPDATE해서, 잠그지 않으면 동시에 한 다른 변경이나 탈퇴를 되돌릴 수 있어요.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    fun findByIdForUpdate(
        @Param("userId") userId: Long,
    ): User?

    fun findAllByIdInAndDeletedAtIsNull(ids: Collection<Long>): List<User>

    @Query("SELECT u.id FROM User u WHERE u.id IN :ids AND u.deletedAt IS NOT NULL")
    fun findWithdrawnIds(
        @Param("ids") ids: Collection<Long>,
    ): List<Long>

    fun findByFriendCodeAndDeletedAtIsNull(friendCode: String): User?

    /** 친구 코드만 읽어요. 코드가 없거나 사용자 행이 없으면 null이에요 */
    @Query("SELECT u.friendCode FROM User u WHERE u.id = :userId")
    fun findFriendCode(
        @Param("userId") userId: Long,
    ): String?

    /** 아직 코드가 없을 때만 채워요. 채웠으면 1이에요. 다른 사람과 겹치면 UQ 위반이 나요 */
    @Modifying
    @Query(
        value = "UPDATE users SET friend_code = :code WHERE id = :userId AND friend_code IS NULL",
        nativeQuery = true,
    )
    fun assignFriendCode(
        @Param("userId") userId: Long,
        @Param("code") code: String,
    ): Int
}
