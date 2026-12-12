package com.kkulevel.friend.domain

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.OffsetDateTime

interface FriendshipRepository : JpaRepository<Friendship, Long> {
    /** 두 사람 사이의 행을 방향과 관계없이 찾으면서 잠가요. 같은 두 사람에 대한 요청을 하나씩 처리해요 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT f FROM Friendship f
        WHERE (f.userId = :a AND f.friendId = :b) OR (f.userId = :b AND f.friendId = :a)
        """,
    )
    fun findPairForUpdate(
        a: Long,
        b: Long,
    ): Friendship?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM Friendship f WHERE f.id = :id")
    fun findByIdForUpdate(id: Long): Friendship?

    /**
     * 두 사람 사이에 행이 없을 때만 넣어요. 넣었으면 1, 이미 있으면 0이에요.
     * 서로 동시에 요청해도 UQ 위반으로 트랜잭션이 깨지지 않고 한 행만 생겨요.
     */
    @Modifying
    @Query(
        value = """
            INSERT INTO friendships (user_id, friend_id, status, created_at)
            VALUES (:userId, :friendId, :status, :createdAt)
            ON CONFLICT DO NOTHING
        """,
        nativeQuery = true,
    )
    fun insertIfAbsent(
        userId: Long,
        friendId: Long,
        status: String,
        createdAt: OffsetDateTime,
    ): Int

    @Query(
        """
        SELECT f FROM Friendship f
        WHERE f.status = :status AND (f.userId = :userId OR f.friendId = :userId)
        """,
    )
    fun findAllInvolving(
        userId: Long,
        status: FriendshipStatus,
    ): List<Friendship>

    fun findAllByFriendIdAndStatusOrderByCreatedAtDescIdDesc(
        friendId: Long,
        status: FriendshipStatus,
    ): List<Friendship>

    /** 내가 보낸 요청(pending)이나 내가 차단한 행(blocked)을 최근 순으로 찾아요 */
    fun findAllByUserIdAndStatusOrderByCreatedAtDescIdDesc(
        userId: Long,
        status: FriendshipStatus,
    ): List<Friendship>

    /** 탈퇴한 사용자의 행을 방향과 상태에 관계없이 모두 지워요 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Friendship f WHERE f.userId = :userId OR f.friendId = :userId")
    fun deleteAllInvolving(userId: Long): Int
}
