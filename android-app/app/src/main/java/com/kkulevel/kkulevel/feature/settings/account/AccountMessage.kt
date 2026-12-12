package com.kkulevel.kkulevel.feature.settings.account

import com.kkulevel.kkulevel.feature.settings.data.AccountErrorCode

/** 12-A·12-B가 스낵바로 보여 주는 실패예요. 칸 아래에 보이는 실패(비밀번호 틀림, 이메일 중복)는 UiState 필드로 둬요 */
enum class AccountMessage {
    NOT_EMAIL_ACCOUNT,
    INVALID_REQUEST,
    NETWORK,
    FAILED,
}

internal fun accountMessageFor(code: String): AccountMessage =
    when (code) {
        AccountErrorCode.NOT_EMAIL_ACCOUNT -> AccountMessage.NOT_EMAIL_ACCOUNT
        AccountErrorCode.INVALID_REQUEST -> AccountMessage.INVALID_REQUEST
        "NETWORK_ERROR", "TIMEOUT" -> AccountMessage.NETWORK
        else -> AccountMessage.FAILED
    }
