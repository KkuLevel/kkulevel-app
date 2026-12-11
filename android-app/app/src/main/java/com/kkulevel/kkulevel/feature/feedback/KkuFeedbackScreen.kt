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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentSummary
import com.kkulevel.kkulevel.core.designsystem.KkuCenteredTextButton
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuMessageState
import com.kkulevel.kkulevel.core.designsystem.KkuNavigationIcon
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScaleRequiredDialog
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme

enum class KkuFeedbackAnswer(val apiValue: String, val title: String, val detail: String, val symbol: String) {
    More("more", "더 꾸몄어", "상대가 나보다 확실히 더 차려입었어요", "↑"),
    Similar("similar", "비슷했어", "거의 같은 수준이었어요", "="),
    Less("less", "덜 꾸몄어", "상대가 나보다 편하게 입었어요", "↓"),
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
                    KkuAppointmentSummary(
                        "${state.dateLabel} · ${state.title}",
                        state.myLevel?.let { "나는 Lv $it${if (it == 3) "으로" else "로"} 감" },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
                        Text("만나 보니, 상대는 너보다…", style = KkuText.ScreenTitle)
                        val names = state.otherNicknames.take(2).joinToString(", ")
                        val companions = when {
                            names.isEmpty() -> "함께한 사람들을"
                            state.otherNicknames.size > 2 -> "$names 외 ${state.otherNicknames.size - 2}명을"
                            else -> "$names 님을"
                        }
                        Text("$companions 떠올리며 골라 주세요", color = KkuColors.MutedText, style = KkuText.BodySmall)
                    }
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Smd)) {
                        for (option in KkuFeedbackAnswer.entries) {
                            KkuFeedbackOption(option, answer == option, !state.submitting) { answer = option }
                        }
                    }
                    Text(
                        "피드백은 다음 레벨 추천을 보정하는 데만 쓰이고, 상대에게 공개되지 않아요.",
                        Modifier.fillMaxWidth(), style = KkuText.Caption, textAlign = TextAlign.Center,
                        color = KkuColors.MutedText,
                    )
                    state.submissionError?.let {
                        Text(it, style = KkuText.Caption, color = MaterialTheme.colorScheme.error)
                    }
                }
                Column(Modifier.padding(horizontal = KkuSpacing.Screen)) {
                    KkuPrimaryButton(
                        "제출", { answer?.let(onSubmit) }, Modifier.fillMaxWidth(),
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
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) KkuColors.Text else KkuColors.Border),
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
            Column {
                Text(option.title, style = KkuText.CardTitle)
                Text(option.detail, style = KkuText.BodySmall, color = KkuColors.MutedText)
            }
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
