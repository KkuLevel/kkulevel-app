package com.kkulevel.kkulevel.feature.auth

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class AuthRulesTest {
    @Test
    fun `비밀번호는 8~64자에 영문과 숫자가 있어야 함`() {
        assertTrue(AuthRules.isPassword("abcd1234"))
        assertFalse(AuthRules.isPassword("abc1234"))
        assertFalse(AuthRules.isPassword("abcdefgh"))
        assertFalse(AuthRules.isPassword("12345678"))
        assertFalse(AuthRules.isPassword("a1".repeat(33)))
    }

    @Test
    fun `비밀번호는 UTF-8 72바이트까지`() {
        assertTrue(AuthRules.isPassword("a1" + "가".repeat(23) + "b")) // 72바이트
        assertFalse(AuthRules.isPassword("a1" + "가".repeat(23) + "bc")) // 73바이트
    }

    @Test
    fun `닉네임은 공백을 지우고 2~10자, 서버처럼 UTF-16 길이로 셈`() {
        assertTrue(AuthRules.isNickname(" 가나 "))
        assertFalse(AuthRules.isNickname(" 가 "))
        assertFalse(AuthRules.isNickname("가".repeat(11)))
        assertFalse(AuthRules.isNickname("😀".repeat(6))) // 서버 길이 12
    }

    @Test
    fun `로그인 뒤 이동 규칙`() {
        val invite = FakeInvite()
        fun next(nickname: String?, onboarded: Boolean, isNew: Boolean = false) =
            destinationAfterLogin(AuthUser(1, nickname, onboarded, isNew), invite)

        assertEquals(AuthDestination.Nickname, next(null, true))
        assertEquals(AuthDestination.Nickname, next("닉", true, isNew = true))
        assertEquals(AuthDestination.OnboardingIntro, next("꾸밈", false))
        assertEquals(AuthDestination.Home, next("꾸밈", true))
    }

    @Test
    fun `초대 코드는 홈으로 갈 때만 쓰고 지움`() {
        val invite = FakeInvite("ABC123")
        assertEquals(
            AuthDestination.OnboardingIntro,
            destinationAfterLogin(AuthUser(1, "꾸밈", false), invite),
        )
        assertEquals("ABC123", invite.code)
        assertEquals(
            AuthDestination.JoinInvite("ABC123"),
            destinationAfterLogin(AuthUser(1, "꾸밈", true), invite),
        )
        assertNull(invite.code)
    }
}
