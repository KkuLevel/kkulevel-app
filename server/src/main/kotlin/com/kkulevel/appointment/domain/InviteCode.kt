package com.kkulevel.appointment.domain

import java.security.SecureRandom
import java.util.Random

/**
 * 초대 코드 (A-1). 사용자가 직접 입력하기도 해서 짧게 만들고, 헷갈리는 글자(0·O, 1·I)는 쓰지 않아요.
 * 32글자 × 6자리라 약 10억 가지예요. 겹치는지는 Service가 저장 전에 확인해요.
 */
object InviteCode {
    const val LENGTH = 6
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val secureRandom = SecureRandom()

    fun generate(random: Random = secureRandom): String =
        buildString(LENGTH) {
            repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
        }

    /** 입력한 코드의 앞뒤 공백을 없애고 대문자로 바꿔요. 소문자로 입력해도 찾을 수 있어요 */
    fun normalize(input: String): String = input.trim().uppercase()
}
