package com.kkulevel.common.auth

/**
 * 로그인한 사용자의 id(토큰의 `sub`)를 Controller 파라미터로 받아요.
 *
 * ```
 * @GetMapping("/me")
 * fun me(@LoginUser userId: Long) = ...
 * ```
 *
 * 요청 본문이나 쿼리로 받은 user_id는 믿지 않고 항상 이 값을 써요.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class LoginUser
