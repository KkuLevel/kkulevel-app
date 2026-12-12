package com.kkulevel.common.event

/**
 * 사용자가 탈퇴했을 때 auth가 발행하는 Spring 애플리케이션 이벤트예요 (internal-api §9).
 * 받는 기능이 auth에 의존하지 않도록 common에 둬요.
 * 탈퇴 트랜잭션 안에서 발행하고, 리스너도 같은 트랜잭션에서 자기 테이블의 그 사용자 행을 지워요.
 * 리스너가 실패하면 탈퇴와 세션 삭제도 함께 롤백돼요.
 */
data class UserWithdrawnEvent(
    val userId: Long,
)
