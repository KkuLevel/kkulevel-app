package com.kkulevel.kkulevel.feature.appointment

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentSummary
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLevelSlider
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScore
import com.kkulevel.kkulevel.core.designsystem.KkuScoreOrientation
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto
import com.kkulevel.kkulevel.core.designsystem.levelLabel
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import java.time.OffsetDateTime

/**
 * 05 레벨 입력
 *
 * 이번 약속에 얼마나 꾸미고 갈지 1~5로 고르고 제출해요. 결과가 나오기 전까지 다시 들어와 고칠 수 있어요 (A-7).
 * 슬라이더를 움직이면 그 레벨의 내 사진이, 없으면 내가 그 점수를 준 기준 착장이 보여요.
 * 참여자 현황은 제출 여부만 보여 줘요. 다른 사람의 레벨은 서버가 보내지 않아요 (A-8).
 */
@Composable
fun LevelInputRoute(
    appointmentId: Long,
    images: AuthenticatedImages,
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: LevelInputViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.load(appointmentId) }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        navigator.showMessage(message)
        viewModel.onMessageShown()
    }
    LaunchedEffect(state.submitted) {
        if (!state.submitted) return@LaunchedEffect
        // 05-B에서 뒤로 가면 05가 아니라 05를 연 화면(10·홈)으로 가요
        navigator.back()
        navigator.open(KkuRoute.LevelWaiting(appointmentId))
    }
    BackHandler(state.submitting) {}
    LevelInputScreen(
        state = state,
        image = { path, description, imageModifier ->
            KkuAuthenticatedPhoto(images, path, description, imageModifier)
        },
        onLevelChange = viewModel::onLevelChange,
        onSubmit = viewModel::submit,
        onOpenResult = {
            navigator.back()
            navigator.open(KkuRoute.Result(appointmentId))
        },
        onRetry = viewModel::retry,
        onBack = navigator::back,
        modifier = modifier,
    )
}

@Composable
fun LevelInputScreen(
    state: LevelInputUiState,
    image: LevelImage,
    onLevelChange: (Int) -> Unit,
    onSubmit: () -> Unit,
    onOpenResult: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader("레벨 입력", onNavigate = if (state.submitting) null else onBack)
        val appointment = state.appointment
        when {
            appointment != null -> LevelInputContent(state, appointment, image, onLevelChange, onSubmit, onOpenResult)
            state.loading -> KkuLoadingState(Modifier.weight(1f))
            else -> KkuErrorState(state.loadError ?: "잠시 후 다시 시도해 주세요", onRetry, Modifier.weight(1f))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.LevelInputContent(
    state: LevelInputUiState,
    appointment: AppointmentDetail,
    image: LevelImage,
    onLevelChange: (Int) -> Unit,
    onSubmit: () -> Unit,
    onOpenResult: () -> Unit,
) {
    val level = state.level
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
    ) {
        KkuAppointmentSummary(appointment.title, appointmentSchedule(appointment.startsAt, appointment.place))
        Spacer(Modifier.height(KkuSpacing.Xl))
        Text("이번 약속에 얼마나 꾸미고 갈까?", Modifier.semantics { heading() }, style = KkuText.Heading)
        Spacer(Modifier.height(KkuSpacing.Lg))
        LevelPhotoCard(
            level = level,
            photoPath = state.photoPath,
            outfitPath = state.outfitPath,
            emptyTitle = if (level == null) "레벨을 골라 주세요" else "내 기준 Lv $level 착장",
            emptySubtitle = if (level == null) "슬라이더를 움직이면 사진이 바뀌어요" else "레벨 사진을 등록하면 여기에 보여요",
            image = image,
        )
        Spacer(Modifier.height(KkuSpacing.Xl))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            KkuScore(level, level?.let(::levelLabel), KkuScoreOrientation.Horizontal)
        }
        Spacer(Modifier.height(KkuSpacing.Md))
        KkuLevelSlider(level, onLevelChange, Modifier.fillMaxWidth(), enabled = state.editable)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(levelLabel(1), style = KkuText.Caption, color = KkuColors.MutedText)
            Text(levelLabel(5), style = KkuText.Caption, color = KkuColors.MutedText)
        }
        Spacer(Modifier.height(KkuSpacing.Xxl))
        ParticipantProgress(
            title = "참여자 입력 현황",
            participants = appointment.participants,
            footnote = "누가 몇 점을 골랐는지는 공개되지 않아요",
            meLabel = "입력 중",
        )
    }
    Column(
        Modifier.fillMaxWidth().background(KkuColors.Surface)
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val notice = state.notice
        if (notice != null) {
            Text(notice, style = KkuText.Caption, color = KkuColors.MutedText, textAlign = TextAlign.Center)
            if (state.canOpenResult) KkuPrimaryButton("결과 보기", onOpenResult, Modifier.fillMaxWidth())
        } else {
            KkuPrimaryButton(
                label = if (state.mySubmitted) "이 레벨로 수정" else "이 레벨로 제출",
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.canSubmit,
                loading = state.submitting,
            )
        }
    }
}

private val PreviewAppointment = AppointmentDetail(
    id = 1, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
    place = "성수역 3번 출구", status = AppointmentStatus.COLLECTING, inviteCode = "K7Q2MX", createdByMe = false,
    myLevel = null, submittedCount = 2, participantCount = 3,
    participants = listOf(
        AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "서연"),
        AppointmentParticipant(isMe = true, isCreator = false, submitted = false),
    ),
)

private val PreviewImage: LevelImage = { _, _, imageModifier -> Box(imageModifier.background(KkuColors.Border)) }

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LevelInputEmptyPreview() {
    KkuTheme {
        LevelInputScreen(
            LevelInputUiState(appointment = PreviewAppointment, loading = false, outfitPaths = emptyMap()),
            PreviewImage, {}, {}, {}, {}, {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun LevelInputOutfitPreview() {
    KkuTheme {
        LevelInputScreen(
            LevelInputUiState(
                appointment = PreviewAppointment, loading = false, picked = 3,
                photoPaths = mapOf(3 to null), outfitPaths = mapOf(3 to "/outfits/3.jpg"),
            ),
            PreviewImage, {}, {}, {}, {}, {},
        )
    }
}
