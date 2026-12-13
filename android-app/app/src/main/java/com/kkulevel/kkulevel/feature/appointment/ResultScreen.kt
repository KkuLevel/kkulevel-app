package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuNavigationIcon
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto
import com.kkulevel.kkulevel.core.designsystem.levelLabel
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuTab
import java.time.OffsetDateTime
import kotlin.math.abs

/**
 * 06 결과
 *
 * 내 스케일로 바꾼 결과 레벨, 그 레벨의 내 사진, 계산에 들어간 인원수만 보여 줘요 (A-9).
 * 결과 레벨은 같은 약속이어도 사람마다 달라요 (C-5). 다른 참여자의 레벨이나 결과는 서버가 보내지 않아요 (A-8).
 * 그 레벨에 내 사진이 없으면 [내 사진 등록하기]로 08-C를 열고, 저장하고 돌아오면 그 레벨 사진을 다시 불러요.
 */
@Composable
fun ResultRoute(
    appointmentId: Long,
    images: AuthenticatedImages,
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: ResultViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.load(appointmentId) }
    // 08-D에서 저장하면 내비게이터가 저장한 레벨을 이 화면에 돌려줘요 (#189)
    val savedLevel by remember(navigator) { navigator.savedPhotoLevel() }.collectAsStateWithLifecycle()
    LaunchedEffect(savedLevel) {
        val level = savedLevel ?: return@LaunchedEffect
        viewModel.onPhotoSaved(level)
        navigator.consumeSavedPhotoLevel()
    }
    ResultScreen(
        state = state,
        image = { path, description, imageModifier, onError ->
            KkuAuthenticatedPhoto(images, path, description, imageModifier, ContentScale.Fit, onError)
        },
        onRegisterPhoto = { level -> navigator.open(KkuRoute.PhotoSource(level, returnToResult = true)) },
        // 아직 결과가 없으면 06 대신 05·05-B로 바꿔 끼워요
        onOpenLevel = { submitted ->
            navigator.back()
            navigator.open(if (submitted) KkuRoute.LevelWaiting(appointmentId) else KkuRoute.LevelInput(appointmentId))
        },
        onHome = { navigator.selectTab(KkuTab.Home) },
        onRetry = viewModel::retry,
        onClose = navigator::back,
        modifier = modifier,
    )
}

@Composable
fun ResultScreen(
    state: ResultUiState,
    image: LevelImage,
    onRegisterPhoto: (level: Int) -> Unit,
    onOpenLevel: (submitted: Boolean) -> Unit,
    onHome: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader("결과", navigation = KkuNavigationIcon.Close, onNavigate = onClose)
        val appointment = state.appointment
        val result = state.result
        when {
            appointment != null && result != null -> ResultContent(appointment, result, state, image, onRegisterPhoto, onClose)
            appointment != null && !state.hasResult -> NoResult(appointment, state.mySubmitted, onOpenLevel, onHome)
            state.loading -> KkuLoadingState(Modifier.weight(1f))
            else -> KkuErrorState(state.loadError ?: "잠시 후 다시 시도해 주세요", onRetry, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ColumnScope.ResultContent(
    appointment: AppointmentDetail,
    result: AppointmentResult,
    state: ResultUiState,
    image: LevelImage,
    onRegisterPhoto: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val level = result.resultLevel
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(appointment.title, style = KkuText.Section, textAlign = TextAlign.Center)
        Text(
            appointmentSchedule(appointment.startsAt, appointment.place),
            style = KkuText.BodySmall, color = KkuColors.MutedText, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(KkuSpacing.Xs))
        Text(
            "참여자 ${result.participantCount}명의 꾸밈 기준을 반영했어요",
            style = KkuText.BodySmall, color = KkuColors.MutedText, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(KkuSpacing.Lg))
        if (level != null) {
            Text("오늘의 추천", Modifier.semantics { heading() }, style = KkuText.Label)
            Text("Lv. $level", style = KkuText.Recommendation)
            Text(levelLabel(level), style = KkuText.CardTitle)
            appointment.myLevel?.let { mine ->
                Spacer(Modifier.height(KkuSpacing.Lg))
                LevelComparison("내 선택", mine, recommended = false)
                LevelComparison("추천", level, recommended = true)
                Spacer(Modifier.height(KkuSpacing.Md))
                Text(recommendationGuide(mine, level), style = KkuText.Body, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(KkuSpacing.Lg))
            LevelPhotoCard(
                level = level,
                photoPath = state.photoPath,
                outfitPath = if (state.photoPath != null) state.outfitPaths?.get(level) else state.outfitPath,
                loading = level !in state.photoPaths && !state.photoFailed ||
                    (state.photoPath == null && state.outfitPaths == null),
                emptyTitle = "내 Lv $level 사진이 아직 없어요",
                emptySubtitle = "마이페이지에서 등록하면 여기에 보여요",
                image = image,
                height = 280.dp,
            )
            if (state.canRegisterPhoto) {
                TextButton({ onRegisterPhoto(level) }) {
                    Text("내 사진 등록하기", style = KkuText.CardTitle, color = KkuColors.Text)
                }
            }
        } else {
            Spacer(Modifier.height(KkuSpacing.Xxl))
            Text(
                "레벨을 입력하지 않아서\n내 결과가 없어요",
                Modifier.semantics { heading() },
                style = KkuText.Heading,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(KkuSpacing.Md))
            Text(
                "결과는 레벨을 입력한 사람에게만 보여요",
                style = KkuText.Body,
                color = KkuColors.SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
    BottomAction { KkuPrimaryButton("확인", onClose, Modifier.fillMaxWidth()) }
}

internal fun recommendationGuide(mine: Int, recommended: Int): String {
    val difference = recommended - mine
    if (difference == 0) return "처음 선택한 레벨 그대로 입어 보세요"
    val steps = listOf("한", "두", "세", "네")[abs(difference) - 1]
    val advice = if (difference > 0) "더 꾸며 보세요" else "더 편하게 입어 보세요"
    return "처음 선택한 것보다 $steps 단계 $advice"
}

@Composable
private fun LevelComparison(label: String, level: Int, recommended: Boolean) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label 레벨 $level" }
            .padding(vertical = KkuSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1.6f), style = KkuText.Label)
        for (step in 1..5) {
            val selected = step == level
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val fill = when {
                    !selected -> KkuColors.MutedSurface
                    recommended -> KkuColors.Primary
                    else -> KkuColors.Text
                }
                Text(
                    "$step", Modifier.widthIn(min = KkuSpacing.Xxl).background(fill, CircleShape).padding(vertical = KkuSpacing.Xs),
                    style = KkuText.CardTitle, textAlign = TextAlign.Center, color = if (selected) KkuColors.OnPrimary else KkuColors.MutedText,
                )
            }
        }
    }
}

/** 결과가 아직 없는 약속(입력받는 중, 취소)으로 들어왔을 때 */
@Composable
private fun ColumnScope.NoResult(
    appointment: AppointmentDetail,
    mySubmitted: Boolean,
    onOpenLevel: (Boolean) -> Unit,
    onHome: () -> Unit,
) {
    val collecting = appointment.status == AppointmentStatus.COLLECTING
    Box(Modifier.weight(1f).fillMaxWidth().padding(KkuSpacing.Screen), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md)) {
            Text(
                closedNotice(appointment.status) ?: "아직 결과가 나오지 않았어요",
                Modifier.semantics { heading() },
                style = KkuText.Heading,
                textAlign = TextAlign.Center,
            )
            if (collecting) {
                Text(
                    "참여자가 모두 레벨을 입력하면 결과가 나와요",
                    style = KkuText.Body,
                    color = KkuColors.SecondaryText,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    BottomAction {
        if (collecting) {
            KkuPrimaryButton(
                if (mySubmitted) "입력 현황 보기" else "레벨 입력하기",
                { onOpenLevel(mySubmitted) },
                Modifier.fillMaxWidth(),
            )
        } else {
            KkuPrimaryButton("홈으로", onHome, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun BottomAction(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(KkuColors.Surface)
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
    ) { content() }
}

private val PreviewAppointment = AppointmentDetail(
    id = 1, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
    place = "성수역 3번 출구", status = AppointmentStatus.RESULTED, inviteCode = "K7Q2MX", createdByMe = false,
    myLevel = 3, submittedCount = 3, participantCount = 3,
    participants = listOf(
        AppointmentParticipant(isMe = true, isCreator = false, submitted = true),
        AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "서연"),
    ),
)

private val PreviewImage: LevelImage = { _, _, imageModifier, _ -> Box(imageModifier.background(KkuColors.Border)) }

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun ResultPreview() {
    KkuTheme {
        ResultScreen(
            ResultUiState(
                appointment = PreviewAppointment, result = AppointmentResult(4, 3), loading = false,
                photoPaths = mapOf(4 to null), outfitPaths = emptyMap(),
            ),
            PreviewImage, {}, {}, {}, {}, {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun ResultNotSubmittedPreview() {
    KkuTheme {
        ResultScreen(
            ResultUiState(appointment = PreviewAppointment, result = AppointmentResult(null, 2), loading = false),
            PreviewImage, {}, {}, {}, {}, {},
        )
    }
}
