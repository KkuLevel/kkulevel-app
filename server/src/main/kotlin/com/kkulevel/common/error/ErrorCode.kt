package com.kkulevel.common.error

import org.springframework.http.HttpStatus

/**
 * 에러 응답의 `code` 값이에요. 앱이 이 이름으로 분기하니까 한번 내보낸 코드는 이름을 바꾸지 않아요.
 * 기능별 코드는 `<대상>_<상태>` 이름으로 이 enum에 추가해요 (예: `APPOINTMENT_NOT_FOUND`).
 */
enum class ErrorCode(
    val status: HttpStatus,
    val defaultMessage: String,
) {
    // 공통
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid request"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "authentication required"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "access denied"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "resource not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "method not allowed"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "too many requests"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "internal server error"),

    // auth
    AUTH_PROVIDER_UNSUPPORTED(HttpStatus.BAD_REQUEST, "login provider is not supported"),
    AUTH_PROVIDER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "login provider is unavailable"),
    AUTH_ID_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "id token is invalid"),
    AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "email or password is incorrect"),
    AUTH_EMAIL_TAKEN(HttpStatus.CONFLICT, "email is already registered"),

    // 401은 앱이 세션 만료로 보고 로그아웃시켜서, 로그인한 사용자의 비밀번호 확인 실패는 400이에요
    AUTH_WRONG_PASSWORD(HttpStatus.BAD_REQUEST, "current password is incorrect"),
    AUTH_NOT_EMAIL_ACCOUNT(HttpStatus.FORBIDDEN, "only email accounts can change email or password"),

    // appointment
    APPOINTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "appointment not found"),
    APPOINTMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "access to this appointment is denied"),
    APPOINTMENT_NOT_COLLECTING(HttpStatus.CONFLICT, "appointment is not collecting levels"),
    APPOINTMENT_ALREADY_CANCELLED(HttpStatus.CONFLICT, "appointment is already cancelled"),
    APPOINTMENT_ALREADY_JOINED(HttpStatus.CONFLICT, "already joined this appointment"),
    APPOINTMENT_NOT_RESULTED(HttpStatus.CONFLICT, "appointment result is not ready"),
    APPOINTMENT_TOO_FEW_SUBMISSIONS(HttpStatus.CONFLICT, "too few participants have submitted levels"),
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "invite code not found"),

    // feedback
    FEEDBACK_NOT_ALLOWED(HttpStatus.FORBIDDEN, "feedback is not allowed for this appointment"),
    FEEDBACK_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "feedback is already submitted for this appointment"),

    // notify
    NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "notification not found"),

    // photo
    PHOTO_INVALID_FILE(HttpStatus.BAD_REQUEST, "photo file is not a supported image"),
    PHOTO_FORBIDDEN(HttpStatus.FORBIDDEN, "photo belongs to another user"),
    PHOTO_NOT_FOUND(HttpStatus.NOT_FOUND, "photo not found"),
    PHOTO_SLOT_FULL(HttpStatus.CONFLICT, "photo slots of this level are full"),
    PHOTO_SLOT_TAKEN(HttpStatus.CONFLICT, "photo slot is taken"),

    // friend
    FRIEND_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "friend code not found"),
    CANNOT_ADD_SELF(HttpStatus.BAD_REQUEST, "cannot add yourself as a friend"),
    ALREADY_FRIEND(HttpStatus.CONFLICT, "already friends"),
    FRIEND_REQUEST_EXISTS(HttpStatus.CONFLICT, "friend request is already pending"),
    FRIEND_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "friend request not found"),
    FRIEND_NOT_FOUND(HttpStatus.NOT_FOUND, "friend not found"),

    // scale
    SCALE_NOT_FITTABLE(HttpStatus.UNPROCESSABLE_CONTENT, "scale cannot be fitted"),
    SCALE_NOT_FOUND(HttpStatus.NOT_FOUND, "scale not found"),
    SCALE_REQUIRED(HttpStatus.CONFLICT, "reference outfit rating is required first"),
    ;

    companion object {
        /** 상태 코드만 아는 에러(Spring이 던진 예외 등)에 붙일 코드를 골라요. */
        fun fromStatus(status: Int): ErrorCode =
            when {
                status == 401 -> UNAUTHORIZED
                status == 403 -> FORBIDDEN
                status == 404 -> NOT_FOUND
                status == 405 -> METHOD_NOT_ALLOWED
                status == 429 -> RATE_LIMITED
                status >= 500 -> INTERNAL_ERROR
                else -> INVALID_REQUEST
            }
    }
}
