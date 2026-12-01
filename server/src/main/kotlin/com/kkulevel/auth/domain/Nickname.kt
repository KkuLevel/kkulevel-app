package com.kkulevel.auth.domain

/** 닉네임 규칙. 01-B 이메일 가입과 01-C·`PATCH /users/me`가 같이 써요. 다른 참여자 화면에 그대로 보여요. */
object Nickname {
    private val LENGTH = 2..10

    const val RULE = "nickname must be 2~10 characters without leading or trailing spaces"

    /** 앞뒤 공백을 지운 값을 돌려줘요. 지운 뒤 2~10자가 아니면 `null`이에요. */
    fun normalize(raw: String): String? = raw.trim().takeIf { it.length in LENGTH }
}
