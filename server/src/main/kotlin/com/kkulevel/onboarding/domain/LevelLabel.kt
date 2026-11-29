package com.kkulevel.onboarding.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable

/** 레벨(1~5)별 구간 설명 문구 (시드, V9). 02 점수 아래와 양 끝에 보여요. */
@Entity
@Immutable
@Table(name = "level_labels")
class LevelLabel(
    @Id
    val level: Int,
    @Column(nullable = false)
    val label: String,
)
