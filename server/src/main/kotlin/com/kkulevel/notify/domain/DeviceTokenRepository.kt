package com.kkulevel.notify.domain

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.OffsetDateTime

interface DeviceTokenRepository : JpaRepository<DeviceToken, Long> {
    fun findByToken(token: String): DeviceToken?

    fun findAllByUserIdIn(userIds: Collection<Long>): List<DeviceToken>

    /**
     * 토큰이 없으면 넣고, 있으면 주인과 플랫폼을 바꿔요.
     * 같은 기기에서 계정을 바꾸면 토큰이 새 사용자에게 옮겨 가요. 확인 후 저장하는 방식과 달리 동시 요청에도 안전해요.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        value = """
            INSERT INTO device_tokens (user_id, token, platform, updated_at)
            VALUES (:userId, :token, :platform, :updatedAt)
            ON CONFLICT (token) DO UPDATE
            SET user_id = EXCLUDED.user_id, platform = EXCLUDED.platform, updated_at = EXCLUDED.updated_at
        """,
        nativeQuery = true,
    )
    fun upsert(
        userId: Long,
        token: String,
        platform: String,
        updatedAt: OffsetDateTime,
    )

    /** 내 토큰일 때만 지워요. 지운 줄 수를 돌려줘요. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM DeviceToken d WHERE d.token = :token AND d.userId = :userId")
    fun deleteByTokenAndUserId(
        token: String,
        userId: Long,
    ): Int

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM DeviceToken d WHERE d.token IN :tokens")
    fun deleteAllByTokenIn(tokens: Collection<String>): Int

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM DeviceToken d WHERE d.userId = :userId")
    fun deleteAllByUserId(userId: Long): Int
}
