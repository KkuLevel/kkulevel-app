package com.kkulevel.common.error

/** 모든 에러 응답의 형식: `{"error": {"code": "...", "message": "..."}}` */
data class ErrorResponse(
    val error: Body,
) {
    data class Body(
        val code: String,
        val message: String,
    )

    companion object {
        fun of(
            code: ErrorCode,
            message: String = code.defaultMessage,
        ) = ErrorResponse(Body(code.name, message))
    }
}
