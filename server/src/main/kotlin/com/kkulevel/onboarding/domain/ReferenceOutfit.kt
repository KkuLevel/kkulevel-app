package com.kkulevel.onboarding.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable

/**
 * 기준 착장 (시드, V9). 실행 중에는 바꾸지 않아요.
 * [level]은 스케일 학습에만 쓰고 앱 응답에는 넣지 않아요 (평가가 기준 쪽으로 쏠리지 않게).
 */
@Entity
@Immutable
@Table(name = "reference_outfits")
class ReferenceOutfit(
    @Id
    val id: Long,
    /** 클래스패스(server/src/main/resources) 기준 상대 경로 */
    @Column(nullable = false)
    val imagePath: String,
    @Column(nullable = false)
    val level: Int,
    @Column(nullable = false)
    val displayOrder: Int,
    /** 쉼표로 나눈 태그 (없을 수 있어요) */
    val tags: String?,
) {
    val tagList: List<String> get() =
        tags
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
}
