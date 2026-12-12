package com.kkulevel.notify.domain

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.OffsetDateTime

interface NotificationSettingRepository : JpaRepository<NotificationSetting, Long> {
    fun findAllByUserIdIn(userIds: Collection<Long>): List<NotificationSetting>

    /** 줄이 없으면 모두 켠 값으로 만들어요. 처음 바꾸는 요청 두 개가 동시에 와도 한 줄만 생겨요. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        value = """
            INSERT INTO notification_settings (user_id, updated_at)
            VALUES (:userId, :updatedAt)
            ON CONFLICT (user_id) DO NOTHING
        """,
        nativeQuery = true,
    )
    fun insertDefaultIfAbsent(
        userId: Long,
        updatedAt: OffsetDateTime,
    )

    /** 다른 종류를 동시에 바꿔도 한쪽 변경이 덮이지 않게 줄을 잠그고 읽어요. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM NotificationSetting s WHERE s.userId = :userId")
    fun findForUpdate(userId: Long): NotificationSetting?

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM NotificationSetting s WHERE s.userId = :userId")
    fun deleteByUserId(userId: Long): Int
}
