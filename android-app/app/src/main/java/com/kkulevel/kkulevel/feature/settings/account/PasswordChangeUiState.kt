package com.kkulevel.kkulevel.feature.settings.account

import com.kkulevel.kkulevel.data.model.AccountInputRules
import com.kkulevel.kkulevel.data.model.PasswordProblem

/** 새 비밀번호 칸 아래에 보여 줄 이유예요 */
enum class NewPasswordError {
    LENGTH,
    MIX,
    TOO_MANY_BYTES,

    /** 서버도 같은 비밀번호면 400 INVALID_REQUEST를 줘요 */
    SAME_AS_CURRENT,
}

data class PasswordChangeUiState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    /** 서버가 AUTH_WRONG_PASSWORD를 줬어요. 지금 비밀번호를 고치면 꺼져요 */
    val wrongPassword: Boolean = false,
    val saving: Boolean = false,
    /** 저장에 성공했어요. 화면이 12로 돌아가요 */
    val saved: Boolean = false,
    val message: AccountMessage? = null,
) {
    /** 새 비밀번호가 비어 있으면 아직 알리지 않아요. 규칙 위반을 먼저 알리고, 규칙에 맞으면 지금 비밀번호와 같은지 봐요 */
    val newPasswordError: NewPasswordError?
        get() {
            if (newPassword.isEmpty()) return null
            return when (AccountInputRules.passwordProblem(newPassword)) {
                PasswordProblem.LENGTH -> NewPasswordError.LENGTH
                PasswordProblem.MIX -> NewPasswordError.MIX
                PasswordProblem.TOO_MANY_BYTES -> NewPasswordError.TOO_MANY_BYTES
                null -> NewPasswordError.SAME_AS_CURRENT.takeIf { newPassword == currentPassword }
            }
        }

    /** 확인 칸을 채웠는데 새 비밀번호와 다르면 확인 칸 아래에 알려요 */
    val confirmMismatch: Boolean get() = confirmPassword.isNotEmpty() && confirmPassword != newPassword

    val canSave: Boolean
        get() =
            !saving &&
                currentPassword.isNotEmpty() &&
                newPassword.isNotEmpty() &&
                newPasswordError == null &&
                confirmPassword == newPassword &&
                !wrongPassword
}
