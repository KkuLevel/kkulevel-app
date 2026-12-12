package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentSummary
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuDoneIcon
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuInfoPill
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSecondaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuTab
import java.time.OffsetDateTime

/**
 * 05-B 제출 후 대기
 *
 * 내가 고른 레벨과 참여자 입력 현황(제출 여부만)을 보여 줘요. 당겨서 새로고침하면 현황을 다시 받아요.
 * 결과가 나오기 전까지 [레벨 수정하기]로 05에 가서 고칠 수 있고, 결과가 나오면 [결과 보기]로 06에 가요.
 */
@Composable
fun LevelWaitingRoute(
    appointmentId: Long,
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: LevelWaitingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.load(appointmentId) }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        navigator.showMessage(message)
        viewModel.onMessageShown()
    }
    LevelWaitingScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onOpenResult = {
            // 06에서 뒤로 가면 05-B가 아니라 05-B를 연 화면(홈·10)으로 가요
            navigator.back()
            navigator.open(KkuRoute.Result(appointmentId))
        },
        // 05는 이 화면 위에 열려요. 05에서 내면 다시 이 화면으로 와요
        onEdit = { navigator.open(KkuRoute.LevelInput(appointmentId)) },
        onHome = { navigator.selectTab(KkuTab.Home) },
        onBack = navigator::back,
        modifier = modifier,
    )
}

@Composable
fun LevelWaitingScreen(
    state: LevelWaitingUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenResult: () -> Unit,
    onEdit: () -> Unit,
    onHome: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader("레벨 입력", onNavigate = onBack)
        val appointment = state.appointment
        when {
            appointment != null -> LevelWaitingContent(state, appointment, onRefresh, onOpenResult, onEdit, onHome)
            state.loading -> KkuLoadingState(Modifier.weight(1f))
            else -> KkuErrorState(state.loadError ?: "잠시 후 다시 시도해 주세요", onRetry, Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.LevelWaitingContent(
    state: LevelWaitingUiState,
    appointment: AppointmentDetail,
    onRefresh: () -> Unit,
    onOpenResult: () -> Unit,
    onEdit: () -> Unit,
    onHome: () -> Unit,
) {
    PullToRefreshBox(state.refreshing, onRefresh, Modifier.weight(1f).fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KkuAppointmentSummary(appointment.title, appointmentSchedule(appointment.startsAt, appointment.place))
            Spacer(Modifier.height(40.dp))
            KkuDoneIcon(large = true)
            Spacer(Modifier.height(KkuSpacing.Xl))
            Text(
                state.headline,
                Modifier.semantics { heading() },
                style = KkuText.Heading,
                textAlign = TextAlign.Center,
            )
            appointment.myLevel?.let { level ->
                Spacer(Modifier.height(KkuSpacing.Md))
                KkuInfoPill("내가 고른 레벨 $level")
            }
            Spacer(Modifier.height(KkuSpacing.Xxl))
            ParticipantProgress(
                title = "입력 현황",
                participants = appointment.participants,
                footnote = state.footnote,
                showBar = true,
            )
        }
    }
    Column(
        Modifier.fillMaxWidth().background(KkuColors.Surface)
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
    ) {
        if (state.hasResult) {
            KkuPrimaryButton("결과 보기", onOpenResult, Modifier.fillMaxWidth())
        } else {
            KkuPrimaryButton("홈으로", onHome, Modifier.fillMaxWidth())
        }
        if (state.editable) KkuSecondaryButton(state.editLabel, onEdit, Modifier.fillMaxWidth())
    }
}

private val PreviewAppointment = AppointmentDetail(
    id = 1, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
    place = "성수역 3번 출구", status = AppointmentStatus.COLLECTING, inviteCode = "K7Q2MX", createdByMe = false,
    myLevel = 3, submittedCount = 2, participantCount = 3,
    participants = listOf(
        AppointmentParticipant(isMe = true, isCreator = false, submitted = true),
        AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = "서연"),
    ),
)

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LevelWaitingPreview() {
    KkuTheme {
        LevelWaitingScreen(LevelWaitingUiState(PreviewAppointment, loading = false), {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LevelWaitingResultedPreview() {
    KkuTheme {
        val resulted = PreviewAppointment.copy(
            status = AppointmentStatus.RESULTED,
            submittedCount = 3,
            participants = PreviewAppointment.participants.map { it.copy(submitted = true) },
        )
        LevelWaitingScreen(LevelWaitingUiState(resulted, loading = false), {}, {}, {}, {}, {}, {})
    }
}
