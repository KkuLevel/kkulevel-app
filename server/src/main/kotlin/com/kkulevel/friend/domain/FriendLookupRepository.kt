package com.kkulevel.friend.domain

import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository

/**
 * 친구 기능이 다른 기능의 테이블을 보는 쿼리를 모아 뒀어요 (#273, docs/erd.md "쓰기 담당 기능").
 * - `users`: 친구 코드를 찾고 처음 한 번 채워요. 닉네임과 탈퇴 여부를 읽어요. 다른 컬럼은 쓰지 않아요.
 * - `appointments`, `appointment_participants`: 함께한 약속 수를 세기만 해요.
 * auth·appointment의 엔티티와 Service는 바꾸지 않으려고 SQL로 읽어요.
 *
 * auth의 `User` 엔티티에는 `friend_code`를 매핑하지 않아야 해요. 매핑하려면 `@Column(updatable = false)`로 둬요.
 * 그러지 않으면 Hibernate가 사용자 행 전체를 UPDATE할 때 여기서 채운 코드를 null로 덮을 수 있어요.
 */
interface FriendLookupRepository : Repository<Friendship, Long> {
    @Query(value = "SELECT friend_code FROM users WHERE id = :userId", nativeQuery = true)
    fun findFriendCode(userId: Long): String?

    /** 아직 코드가 없을 때만 채워요. 채웠으면 1이에요. 다른 사람과 겹치면 UQ 위반이 나요 */
    @Modifying
    @Query(
        value = "UPDATE users SET friend_code = :code WHERE id = :userId AND friend_code IS NULL",
        nativeQuery = true,
    )
    fun assignFriendCode(
        userId: Long,
        code: String,
    ): Int

    /** 탈퇴하지 않은 사용자만 찾아요 */
    @Query(
        value = "SELECT id FROM users WHERE friend_code = :code AND deleted_at IS NULL",
        nativeQuery = true,
    )
    fun findActiveUserIdByFriendCode(code: String): Long?

    /** 탈퇴하지 않은 사용자의 id와 닉네임이에요. 탈퇴한 사람은 목록에서 빼려고 써요 */
    @Query(
        value = "SELECT id, nickname FROM users WHERE id IN (:userIds) AND deleted_at IS NULL",
        nativeQuery = true,
    )
    fun findActiveUsers(userIds: Collection<Long>): List<ActiveUser>

    /**
     * [userId]와 [friendIds]의 각 사람이 함께 참여한(`joined`) 약속 수예요. 취소된 약속은 세지 않아요.
     * 함께한 약속이 없는 친구는 결과에 없어요.
     */
    @Query(
        value = """
            SELECT theirs.user_id AS id, count(*) AS total
            FROM appointment_participants mine
            JOIN appointment_participants theirs ON theirs.appointment_id = mine.appointment_id
            JOIN appointments a ON a.id = mine.appointment_id
            WHERE mine.user_id = :userId
              AND mine.status = 'joined'
              AND theirs.user_id IN (:friendIds)
              AND theirs.status = 'joined'
              AND a.status <> 'cancelled'
            GROUP BY theirs.user_id
        """,
        nativeQuery = true,
    )
    fun countSharedAppointments(
        userId: Long,
        friendIds: Collection<Long>,
    ): List<SharedAppointmentCount>
}

interface ActiveUser {
    val id: Long
    val nickname: String?
}

interface SharedAppointmentCount {
    val id: Long
    val total: Long
}
