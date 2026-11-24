package com.kkulevel.photo.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

@Entity
@Table(name = "level_photos")
class LevelPhoto(
    @Column(nullable = false)
    val userId: Long,
    @Column(nullable = false)
    var level: Int,
    @Column(nullable = false)
    var slot: Int,
    @Column(nullable = false)
    var imagePath: String,
    @Column(nullable = false)
    var thumbPath: String,
    @Column(nullable = false)
    val createdAt: OffsetDateTime,
    @Column(nullable = false)
    var updatedAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    fun moveTo(
        level: Int,
        slot: Int,
    ) {
        this.level = level
        this.slot = slot
    }

    fun assignFiles(
        imagePath: String,
        thumbPath: String,
        at: OffsetDateTime,
    ) {
        this.imagePath = imagePath
        this.thumbPath = thumbPath
        this.updatedAt = at
    }

    companion object {
        const val MIN_LEVEL = 1
        const val MAX_LEVEL = 5
        const val MIN_SLOT = 1
        const val MAX_SLOT = 3
    }
}
