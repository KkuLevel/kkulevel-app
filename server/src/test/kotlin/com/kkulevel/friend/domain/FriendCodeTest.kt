package com.kkulevel.friend.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.Random

class FriendCodeTest {
    @Test
    fun `친구 코드는 헷갈리는 글자 없이 8자리 대문자와 숫자로 만든다`() {
        val random = Random(42)

        repeat(1_000) {
            val code = FriendCode.generate(random)

            assertThat(code).matches("[A-Z2-9]{8}")
            assertThat(code).doesNotContain("0", "O", "1", "I")
        }
    }

    @Test
    fun `입력한 코드는 공백을 없애고 대문자로 바꿔서 찾는다`() {
        assertThat(FriendCode.normalize("  kx7m2q9a\n")).isEqualTo("KX7M2Q9A")
    }
}
