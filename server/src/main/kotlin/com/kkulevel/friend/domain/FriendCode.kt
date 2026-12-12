package com.kkulevel.friend.domain

import java.security.SecureRandom
import java.util.Random

/**
 * 친구 코드. 초대 코드처럼 헷갈리는 글자(0·O, 1·I)는 쓰지 않아요.
 * 32글자 × 8자리라 약 1조 가지예요. 겹치면 `users.friend_code`의 UQ가 막고 Service가 다시 만들어요.
 */
object FriendCode {
    const val LENGTH = 8

    /** 입력은 `users.friend_code` 컬럼 길이까지만 받아요 */
    const val MAX_INPUT_LENGTH = 16
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val secureRandom = SecureRandom()

    fun generate(random: Random = secureRandom): String =
        buildString(LENGTH) {
            repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
        }

    /** 입력한 코드의 앞뒤 공백을 없애고 대문자로 바꿔요 */
    fun normalize(input: String): String = input.trim().uppercase()
}
