package com.kkulevel.kkulevel.feature.feedback

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FeedbackScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun answersDescribeTheOtherParticipants() {
        val answers = mutableListOf<FeedbackAnswer>()
        compose.setContent {
            KkuTheme {
                KkuFeedbackScreen(
                    KkuFeedbackUiState.Ready(7, "성수 브런치", "어제", 4),
                    {}, {}, { answers += it.answer }, {}, {},
                )
            }
        }
        val send = compose.onNodeWithText("피드백 보내기").assertIsNotEnabled()
        for (label in listOf("나보다 더 꾸몄어요", "나와 비슷했어요", "나보다 덜 꾸몄어요")) {
            compose.onNodeWithText(label).performClick().assertIsSelected()
            send.performClick()
        }
        assertEquals(listOf(FeedbackAnswer.MORE, FeedbackAnswer.SIMILAR, FeedbackAnswer.LESS), answers)
    }
}
