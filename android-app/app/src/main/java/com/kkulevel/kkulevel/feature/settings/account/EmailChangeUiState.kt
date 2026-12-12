package com.kkulevel.kkulevel.feature.settings.account

import com.kkulevel.kkulevel.data.model.AccountInputRules

data class EmailChangeUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val currentEmail: String = "",
    val newEmail: String = "",
    val password: String = "",
    /** 서버가 AUTH_EMAIL_TAKEN을 줬어요. 새 이메일을 고치면 꺼져요 */
    val emailTaken: Boolean = false,
    /** 서버가 AUTH_WRONG_PASSWORD를 줬어요. 비밀번호를 고치면 꺼져요 */
    val wrongPassword: Boolean = false,
    val saving: Boolean = false,
    /** 저장에 성공했어요. 화면이 12로 돌아가요 */
    val saved: Boolean = false,
    val message: AccountMessage? = null,
) {
    private val trimmedEmail: String get() = newEmail.trim()

    val canSave: Boolean
        get() =
            !isLoading &&
                !loadFailed &&
                !saving &&
                AccountInputRules.isEmail(trimmedEmail) &&
                !trimmedEmail.equals(currentEmail, ignoreCase = true) &&
                password.isNotEmpty() &&
                !emailTaken &&
                !wrongPassword
}
