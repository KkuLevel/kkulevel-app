package com.kkulevel.friend.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/**
 * 두 사람 사이의 관계 한 줄이에요. 방향과 관계없이 두 사람 사이에는 행이 하나뿐이에요 (`uq_friendships_pair`).
 * [userId]는 요청한 사람(차단이면 차단한 사람), [friendId]는 받은 사람(차단이면 차단당한 사람)이에요.
 * 거절과 삭제는 행을 지워요.
 */
@Entity
@Table(name = "friendships")
class Friendship(
    @Column(nullable = false)
    var userId: Long,
    @Column(nullable = false)
    var friendId: Long,
    @Column(nullable = false)
    var status: FriendshipStatus,
    @Column(nullable = false)
    var createdAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    /** [userId] 쪽에서 본 상대의 id예요 */
    fun otherThan(userId: Long): Long = if (this.userId == userId) friendId else this.userId

    fun accept() {
        status = FriendshipStatus.ACCEPTED
    }

    /** 친구든 요청 중이든 [blockerId]가 상대를 차단한 행으로 바꿔요 */
    fun blockBy(
        blockerId: Long,
        now: OffsetDateTime,
    ) {
        val blockedId = otherThan(blockerId)
        userId = blockerId
        friendId = blockedId
        status = FriendshipStatus.BLOCKED
        createdAt = now
    }
}
