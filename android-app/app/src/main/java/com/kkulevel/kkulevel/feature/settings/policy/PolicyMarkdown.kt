package com.kkulevel.kkulevel.feature.settings.policy

/** 12-C가 그리는 문단 한 덩어리예요 */
sealed interface PolicyBlock {
    /** `시행일:`로 시작하는 줄 */
    data class Effective(val text: String) : PolicyBlock

    /** `## ` 제목 */
    data class Heading(val text: String) : PolicyBlock

    /** `- ` 글머리 항목 */
    data class Bullet(val text: String) : PolicyBlock

    /** `1. ` 번호 항목. 번호는 문서에 적힌 그대로예요 */
    data class Numbered(val number: String, val text: String) : PolicyBlock

    data class Paragraph(val text: String) : PolicyBlock
}

private val NUMBERED = Regex("""^(\d+\.)\s+(.*)$""")

/**
 * `docs/terms.md`·`docs/privacy.md`에 쓰는 마크다운만 읽어요.
 * `# ` 문서 제목은 상단 바 제목과 겹쳐서 빼고, 빈 줄은 문단 사이 구분으로만 써요
 */
fun parsePolicyMarkdown(markdown: String): List<PolicyBlock> =
    markdown.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("# ") }
        .map { line ->
            val numbered = NUMBERED.matchEntire(line)
            when {
                line.startsWith("## ") -> PolicyBlock.Heading(line.removePrefix("## ").trim())
                line.startsWith("- ") -> PolicyBlock.Bullet(line.removePrefix("- ").trim())
                numbered != null -> PolicyBlock.Numbered(numbered.groupValues[1], numbered.groupValues[2])
                line.startsWith("시행일:") -> PolicyBlock.Effective(line)
                else -> PolicyBlock.Paragraph(line)
            }
        }.toList()
