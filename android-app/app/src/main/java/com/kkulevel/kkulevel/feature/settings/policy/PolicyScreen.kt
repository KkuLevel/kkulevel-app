package com.kkulevel.kkulevel.feature.settings.policy

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.feature.settings.SettingsLoadFailed
import com.kkulevel.kkulevel.feature.settings.SettingsNavBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kkulevel.kkulevel.feature.settings.SettingsWireframeStyle as Style

/** 앱에 넣어 둔 문서예요. 원본은 저장소의 `docs/terms.md`, `docs/privacy.md`이고 `res/raw`에 똑같이 복사해 둬요 */
enum class PolicyDocument(
    @StringRes val title: Int,
    @RawRes val raw: Int,
) {
    TERMS(R.string.settings_terms, R.raw.terms_of_service),
    PRIVACY(R.string.settings_privacy, R.raw.privacy_policy),
}

private sealed interface PolicyLoad {
    data object Loading : PolicyLoad

    data object Failed : PolicyLoad

    data class Loaded(val blocks: List<PolicyBlock>) : PolicyLoad
}

/** 12-C 약관·방침 보기. 서버 없이 앱에 든 문서를 읽어서 보여 줘요 */
@Composable
fun PolicyRoute(
    document: PolicyDocument,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    var attempt by rememberSaveable { mutableIntStateOf(0) }
    val load by produceState<PolicyLoad>(PolicyLoad.Loading, document, attempt) {
        value = PolicyLoad.Loading
        value =
            try {
                val text =
                    withContext(Dispatchers.IO) {
                        resources.openRawResource(document.raw).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }
                PolicyLoad.Loaded(parsePolicyMarkdown(text))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PolicyLoad.Failed
            }
    }
    Column(modifier.fillMaxSize().background(Style.Background)) {
        SettingsNavBar(stringResource(document.title), onBack)
        when (val current = load) {
            PolicyLoad.Loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Style.Accent)
                }

            PolicyLoad.Failed ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    SettingsLoadFailed({ attempt++ }, message = stringResource(R.string.policy_load_failed))
                }

            is PolicyLoad.Loaded -> PolicyScreen(current.blocks)
        }
    }
}

@Composable
fun PolicyScreen(
    blocks: List<PolicyBlock>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Style.BodyPadding),
    ) {
        Spacer(Modifier.height(Style.DocTop))
        blocks.forEachIndexed { index, block ->
            if (index > 0) Spacer(Modifier.height(gapBefore(blocks[index - 1], block)))
            PolicyBlockText(block)
        }
        Spacer(Modifier.height(Style.DocBottom))
    }
}

/** 와이어프레임 간격: 시행일 뒤 16, 제목 앞 20·뒤 8, 글머리끼리 4, 나머지 문단 사이 8 */
private fun gapBefore(
    previous: PolicyBlock,
    current: PolicyBlock,
): Dp =
    when {
        previous is PolicyBlock.Effective -> Style.DocEffectiveBottom
        current is PolicyBlock.Heading -> Style.DocHeadingTop
        previous is PolicyBlock.Heading -> Style.DocHeadingBottom
        previous.isListItem() && current.isListItem() -> Style.DocListGap
        else -> Style.DocBlockGap
    }

private fun PolicyBlock.isListItem() = this is PolicyBlock.Bullet || this is PolicyBlock.Numbered

@Composable
private fun PolicyBlockText(block: PolicyBlock) {
    when (block) {
        is PolicyBlock.Effective ->
            Text(
                block.text,
                style = docStyle(Style.DocEffectiveSize, FontWeight.Normal, lineHeight = TextUnit.Unspecified),
                color = Style.Gray,
            )
        is PolicyBlock.Heading ->
            Text(
                block.text,
                modifier = Modifier.semantics { heading() },
                style = docStyle(Style.DocHeadingSize, FontWeight.Bold, lineHeight = TextUnit.Unspecified),
                color = Style.Text,
            )
        is PolicyBlock.Bullet -> ListItem(marker = "•", text = block.text)
        is PolicyBlock.Numbered -> ListItem(marker = block.number, text = block.text)
        is PolicyBlock.Paragraph -> Text(block.text, style = bodyStyle(), color = Style.SecondaryText)
    }
}

/** 표시와 본문을 나눠서 줄이 바뀌어도 본문이 표시 뒤에 맞춰져요 */
@Composable
private fun ListItem(
    marker: String,
    text: String,
) {
    // 표시와 본문을 한 항목으로 읽어 줘요
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Style.DocMarkerGap),
    ) {
        Text(marker, style = bodyStyle(), color = Style.SecondaryText)
        Text(text, modifier = Modifier.weight(1f), style = bodyStyle(), color = Style.SecondaryText)
    }
}

private fun bodyStyle(): TextStyle = docStyle(Style.DocBodySize, FontWeight.Normal)

private fun docStyle(
    size: TextUnit,
    weight: FontWeight,
    lineHeight: TextUnit = Style.DocLineHeight.em,
): TextStyle = KkuText.Body.copy(fontSize = size, fontWeight = weight, lineHeight = lineHeight)

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun PolicyScreenPreview() {
    KkuTheme {
        PolicyScreen(
            parsePolicyMarkdown(
                """
                # 꾸레벨 서비스 이용약관

                시행일: 2026년 12월 13일

                ## 제1조 (목적)

                이 약관은 꾸레벨 앱과 서비스를 이용하는 조건을 정합니다.

                ## 제2조 (용어)

                1. "이용자"는 서비스에 가입한 사람입니다.
                2. "약속"은 이용자가 만들고 다른 이용자를 초대하는 모임입니다.
                - 글머리 항목
                """.trimIndent(),
            ),
        )
    }
}
