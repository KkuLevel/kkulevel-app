package com.kkulevel.appointment.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.Random

class InviteCodeTest {
    @Test
    fun `초대 코드는 헷갈리는 글자 없이 6자리 대문자와 숫자로 만든다`() {
        val random = Random(42)

        repeat(1_000) {
            val code = InviteCode.generate(random)

            assertThat(code).hasSize(InviteCode.LENGTH)
            assertThat(code).matches("[A-Z2-9]{6}")
            assertThat(code).doesNotContain("0", "O", "1", "I")
        }
    }

    @Test
    fun `입력한 코드는 공백을 없애고 대문자로 바꿔서 찾는다`() {
        assertThat(InviteCode.normalize("  ab3k9z\n")).isEqualTo("AB3K9Z")
    }
}
