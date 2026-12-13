package com.kkulevel.kkulevel.feature.feedback

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuCenteredTextButton
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuMessageState
import com.kkulevel.kkulevel.core.designsystem.KkuNavigationIcon
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuScaleRequiredDialog
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.core.designsystem.levelLabel
import com.kkulevel.kkulevel.data.model.FeedbackAnswer

enum class KkuFeedbackAnswer(val answer: FeedbackAnswer, val title: String, val symbol: String) {
    More(FeedbackAnswer.MORE, "나보다 더 꾸몄어요", "↑"),
    Similar(FeedbackAnswer.SIMILAR, "나와 비슷했어요", "="),
    Less(FeedbackAnswer.LESS, "나보다 덜 꾸몄어요", "↓"),
}

sealed interface KkuFeedbackUiState {
    data object Loading : KkuFeedbackUiState
    data object Unavailable : KkuFeedbackUiState
    data class Error(val message: String) : KkuFeedbackUiState
    data class Ready(
        val appointmentId: Long,
        val title: String,
        val dateLabel: String,
        val myLevel: Int?,
        val otherNicknames: List<String> = emptyList(),
        val submitting: Boolean = false,
        val submissionError: String? = null,
        val needsScale: Boolean = false,
    ) : KkuFeedbackUiState
}

@Composable
fun KkuFeedbackScreen(
    state: KkuFeedbackUiState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onSubmit: (KkuFeedbackAnswer) -> Unit,
    onAssess: () -> Unit,
    onDismissAssessment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader(
            "피드백",
            navigation = KkuNavigationIcon.Close,
            onNavigate = if (state is KkuFeedbackUiState.Ready && state.submitting) null else onClose,
        )
        when (state) {
            KkuFeedbackUiState.Loading -> KkuLoadingState()
            KkuFeedbackUiState.Unavailable -> KkuMessageState(
                "이미 남겼거나 피드백을 남길 수 없는 약속이에요",
                actionLabel = "닫기",
                onAction = onClose,
            )
            is KkuFeedbackUiState.Error -> KkuErrorState(state.message, onRetry)
            is KkuFeedbackUiState.Ready -> {
                var answer by rememberSaveable(state.appointmentId) { mutableStateOf<KkuFeedbackAnswer?>(null) }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(KkuSpacing.Screen),
                    verticalArrangement = Arrangement.spacedBy(KkuSpacing.Lg),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
                        Text(state.dateLabel, style = KkuText.BodySmall, color = KkuColors.MutedText)
                        Text(state.title, style = KkuText.Section)
                        state.myLevel?.let {
                            Text("당시 내 추천   Lv. $it  ·  ${levelLabel(it)}", style = KkuText.Body)
                        }
                    }
                    Text("만나 보니 다른 분들은 나와 비교해 어떻게 입고 왔나요?", style = KkuText.ScreenTitle)
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Smd)) {
                        for (option in KkuFeedbackAnswer.entries) {
                            KkuFeedbackOption(option, answer == option, !state.submitting) { answer = option }
                        }
                    }
                    Text(
                        "다음 추천에 반영할게요. 다른 사람에게는 공개되지 않아요.",
                        Modifier.fillMaxWidth(), style = KkuText.BodySmall, textAlign = TextAlign.Center,
                        color = KkuColors.MutedText,
                    )
                    state.submissionError?.let {
                        Text(it, style = KkuText.Caption, color = MaterialTheme.colorScheme.error)
                    }
                }
                Column(Modifier.padding(horizontal = KkuSpacing.Screen)) {
                    KkuPrimaryButton(
                        "피드백 보내기", { answer?.let(onSubmit) }, Modifier.fillMaxWidth(),
                        enabled = answer != null, loading = state.submitting,
                    )
                    KkuCenteredTextButton("건너뛰기", { if (!state.submitting) onClose() })
                }
                if (state.needsScale) KkuScaleRequiredDialog(onDismissAssessment, onAssess)
            }
        }
    }
}

@Composable
private fun KkuFeedbackOption(option: KkuFeedbackAnswer, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(KkuRadius.Card)
    val color = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
        color = if (selected) KkuColors.SubtleSurface else color.surface,
        shape = shape,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) KkuColors.Primary else KkuColors.Border),
    ) {
        Row(
            Modifier.padding(KkuSpacing.Lg),
            horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).background(if (selected) color.primary else KkuColors.MutedSurface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(option.symbol, style = KkuText.Section, color = if (selected) color.onPrimary else KkuColors.Text)
            }
            Text(option.title, Modifier.weight(1f), style = KkuText.CardTitle)
            if (selected) Icon(painterResource(R.drawable.symbol_check_24), null, tint = KkuColors.Primary)
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun KkuFeedbackScreenPreview() {
    KkuTheme {
        KkuFeedbackScreen(
            KkuFeedbackUiState.Ready(7, "토요일 성수 브런치", "어제", 4, listOf("민지", "서연")),
            {}, {}, {}, {}, {},
        )
    }
}
