package com.kkulevel.kkulevel.data.model

/**
 * 서버(`auth/dto/AuthDtos.kt`)와 같은 이메일·비밀번호 입력 규칙이에요.
 * 01 가입(`feature/auth`)과 12-A·12-B(`feature/settings`)가 같이 써서 `data/`에 둬요.
 */
object AccountInputRules {
    const val EMAIL_MAX = 320
    const val PASSWORD_MIN = 8
    const val PASSWORD_MAX = 64

    /** bcrypt가 받는 한도. 한글은 한 글자가 3바이트라 64자 안에서도 넘을 수 있어요. */
    private const val PASSWORD_MAX_BYTES = 72

    private val EMAIL = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")

    fun isEmail(value: String): Boolean = EMAIL.matches(value)

    fun isPassword(value: String): Boolean = passwordProblem(value) == null

    fun fitsPasswordBytes(value: String): Boolean =
        value.toByteArray(Charsets.UTF_8).size <= PASSWORD_MAX_BYTES

    /** 새 비밀번호가 규칙에 안 맞는 이유예요. 맞으면 null이에요. 여러 개가 걸리면 길이, 섞기, 바이트 순으로 하나만 알려요. */
    fun passwordProblem(value: String): PasswordProblem? =
        when {
            value.length !in PASSWORD_MIN..PASSWORD_MAX -> PasswordProblem.LENGTH
            value.none { it in 'A'..'Z' || it in 'a'..'z' } || value.none { it in '0'..'9' } -> PasswordProblem.MIX
            !fitsPasswordBytes(value) -> PasswordProblem.TOO_MANY_BYTES
            else -> null
        }
}

enum class PasswordProblem {
    /** 8자보다 짧거나 64자보다 길어요 */
    LENGTH,

    /** 영문과 숫자가 둘 다 있지 않아요 */
    MIX,

    /** UTF-8로 72바이트를 넘어요 */
    TOO_MANY_BYTES,
}
