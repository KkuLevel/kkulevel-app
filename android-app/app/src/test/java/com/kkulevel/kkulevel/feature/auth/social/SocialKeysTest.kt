package com.kkulevel.kkulevel.feature.auth.social

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue

class SocialKeysTest {
    @Test
    fun `nonce는 32바이트 base64url(패딩 없음)이고 매번 다름`() {
        val nonce = newNonce()
        assertEquals(43, nonce.length)
        assertTrue(Regex("[A-Za-z0-9_-]+").matches(nonce))
        assertNotEquals(nonce, newNonce())
    }

    @Test
    fun `비었거나 자리값이면 키가 없는 빌드`() {
        assertFalse(isConfiguredKey(""))
        assertFalse(isConfiguredKey("  "))
        assertFalse(isConfiguredKey("disabled"))
        assertTrue(isConfiguredKey("test-key"))
    }

    @Test
    fun `키가 없는 빌드는 카카오 SDK를 초기화하지 않음`() {
        val initialized = mutableListOf<String>()
        assertFalse(initIfConfigured("") { initialized += it })
        assertFalse(initIfConfigured("disabled") { initialized += it })
        assertTrue(initialized.isEmpty())

        assertTrue(initIfConfigured("test-key") { initialized += it })
        assertEquals(listOf("test-key"), initialized)
    }
}
