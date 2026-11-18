package com.kkulevel.photo.domain

import org.springframework.data.jpa.repository.JpaRepository

interface LevelPhotoRepository : JpaRepository<LevelPhoto, Long> {
    fun findAllByUserIdOrderByLevelAscSlotAsc(userId: Long): List<LevelPhoto>

    fun findAllByUserIdAndLevelOrderBySlotAsc(
        userId: Long,
        level: Int,
    ): List<LevelPhoto>

    fun existsByUserIdAndLevelAndSlot(
        userId: Long,
        level: Int,
        slot: Int,
    ): Boolean
}
