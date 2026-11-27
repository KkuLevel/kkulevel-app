package com.kkulevel.notify.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime

/** 등록·갱신은 [DeviceTokenRepository.upsert]로만 해요 (같은 토큰이 동시에 와도 한 줄만 남게). */
@Entity
@Table(name = "device_tokens")
class DeviceToken(
    @Column(nullable = false)
    val userId: Long,
    @Column(nullable = false)
    val token: String,
    @Column(nullable = false)
    val platform: DevicePlatform,
    @Column(nullable = false)
    val updatedAt: OffsetDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
