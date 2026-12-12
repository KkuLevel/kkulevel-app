package com.kkulevel.kkulevel.feature.settings.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PolicyMarkdownTest {
    @Test
    fun `줄 모양마다 블록을 나눈다`() {
        val blocks =
            parsePolicyMarkdown(
                """
                # 꾸레벨 서비스 이용약관

                시행일: 2026년 12월 13일

                ## 제1조 (목적)

                이 약관은 조건을 정합니다.

                1. "이용자"는 가입한 사람입니다.
                10. 열 번째 항목
                - 글머리 항목
                """.trimIndent(),
            )

        assertEquals(
            listOf(
                PolicyBlock.Effective("시행일: 2026년 12월 13일"),
                PolicyBlock.Heading("제1조 (목적)"),
                PolicyBlock.Paragraph("이 약관은 조건을 정합니다."),
                PolicyBlock.Numbered("1.", "\"이용자\"는 가입한 사람입니다."),
                PolicyBlock.Numbered("10.", "열 번째 항목"),
                PolicyBlock.Bullet("글머리 항목"),
            ),
            blocks,
        )
    }

    @Test
    fun `앱에 넣은 문서는 docs 원본과 같다`() {
        // 단위 테스트의 작업 폴더는 android-app/app이에요
        val pairs =
            mapOf(
                "../../docs/terms.md" to "src/main/res/raw/terms_of_service.md",
                "../../docs/privacy.md" to "src/main/res/raw/privacy_policy.md",
            )
        pairs.forEach { (source, raw) ->
            val original = File(source)
            assertTrue("${original.absolutePath}가 없어요", original.isFile)
            assertEquals("$raw 를 $source 에서 다시 복사해 주세요", original.readText(), File(raw).readText())
        }
    }

    @Test
    fun `원본 문서는 제목을 빼고 모두 그릴 수 있는 블록이 된다`() {
        listOf("src/main/res/raw/terms_of_service.md", "src/main/res/raw/privacy_policy.md").forEach { path ->
            val blocks = parsePolicyMarkdown(File(path).readText())
            assertTrue(blocks.first() is PolicyBlock.Effective)
            assertTrue(blocks.any { it is PolicyBlock.Heading })
            assertTrue(blocks.none { it is PolicyBlock.Paragraph && it.text.startsWith("#") })
        }
    }
}
