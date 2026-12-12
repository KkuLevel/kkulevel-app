package com.kkulevel.common.error

import java.time.Duration

/**
 * API 에러는 이 예외로만 던져요. 전역 예외 처리가 `{"error": {"code", "message"}}`로 바꿔요.
 *
 * ```
 * throw ApiException(ErrorCode.APPOINTMENT_NOT_FOUND, "appointment $id not found")
 * ```
 *
 * `message`는 개발자용이에요. 비밀번호, 토큰, 다른 사용자의 정보는 넣지 않아요.
 * [retryAfter]를 넣으면 응답에 `Retry-After`([retryAfterSeconds], 초 올림)를 붙여요. 429 `RATE_LIMITED`에 써요.
 */
class ApiException(
    val errorCode: ErrorCode,
    message: String = errorCode.defaultMessage,
    val retryAfter: Duration? = null,
) : RuntimeException(message)
