package com.kkulevel.kkulevel.feature.appointment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuInfoRow
import com.kkulevel.kkulevel.core.designsystem.KkuInput
import com.kkulevel.kkulevel.core.designsystem.KkuNavigationIcon
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuScaleRequiredDialog
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSecondaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.ParticipantStatus
import com.kkulevel.kkulevel.navigation.AppointmentEntry
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuTab
import java.time.OffsetDateTime

/**
 * 04-B 초대 코드로 약속 참여
 *
 * 앱에는 초대 링크와 초대 푸시가 없어서 6자리 코드를 넣어 들어와요 (#183).
 * 코드를 넣으면 약속을 미리 보여 주고 [참여] 또는 [거절]을 골라요. 경로로 코드가 오면 바로 미리보기를 불러요.
 */
@Composable
fun AppointmentJoinRoute(
    inviteCode: String?,
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: AppointmentJoinViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, inviteCode) { viewModel.start(inviteCode) }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        navigator.showMessage(message)
        viewModel.onMessageShown()
    }
    LaunchedEffect(state.destination) {
        when (val destination = state.destination) {
            is JoinDestination.Joined -> navigator.afterAppointmentEntry(destination.appointmentId, AppointmentEntry.Joined)
            JoinDestination.Declined -> navigator.selectTab(KkuTab.Home)
            null -> Unit
        }
    }
    BackHandler(state.busy) {}
    AppointmentJoinScreen(
        state = state,
        onCodeChange = viewModel::onCodeChange,
        onLookUp = viewModel::lookUp,
        onJoin = viewModel::join,
        onDecline = viewModel::decline,
        onOpenAppointment = { id ->
            navigator.back()
            navigator.open(KkuRoute.AppointmentDetail(id))
        },
        onHome = { navigator.selectTab(KkuTab.Home) },
        onClose = navigator::back,
        onAssess = {
            viewModel.onAssess()
            navigator.open(KkuRoute.OnboardingIntro)
        },
        onDismissScale = viewModel::onScaleDialogClosed,
        modifier = modifier,
    )
}

@Composable
fun AppointmentJoinScreen(
    state: AppointmentJoinUiState,
    onCodeChange: (String) -> Unit,
    onLookUp: () -> Unit,
    onJoin: () -> Unit,
    onDecline: () -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onHome: () -> Unit,
    onClose: () -> Unit,
    onAssess: () -> Unit,
    onDismissScale: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.systemBars).only(WindowInsetsSides.Bottom)),
    ) {
        KkuScreenHeader(
            "초대",
            navigation = KkuNavigationIcon.Close,
            onNavigate = if (state.busy) null else onClose,
        )
        val preview = state.preview
        if (preview == null) {
            CodeStep(state, onCodeChange, onLookUp)
        } else {
            PreviewStep(state, preview, onJoin, onDecline, onOpenAppointment, onHome)
        }
    }
    if (state.needsScale) KkuScaleRequiredDialog(onDismiss = onDismissScale, onAssess = onAssess)
}

@Composable
private fun ColumnScope.CodeStep(
    state: AppointmentJoinUiState,
    onCodeChange: (String) -> Unit,
    onLookUp: () -> Unit,
) {
    // 코드 없이 들어오면 바로 입력할 수 있게 칸에 포커스를 줘요. 화면을 다시 그려도 한 번만 해요.
    val focus = remember { FocusRequester() }
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused && state.code.isEmpty()) focus.requestFocus()
        focused = true
    }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Xxl),
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
    ) {
        Text("초대 코드를 입력해 주세요", Modifier.semantics { heading() }, style = KkuText.ScreenTitle)
        Text("약속을 만든 사람에게 받은 6자리 코드예요", style = KkuText.Body, color = KkuColors.MutedText)
        KkuInput(
            label = "초대 코드",
            value = state.code,
            onValueChange = onCodeChange,
            modifier = Modifier.fillMaxWidth().padding(top = KkuSpacing.Xl).focusRequester(focus),
            placeholder = "예: K7Q2MX",
            errorMessage = state.codeError,
            enabled = !state.busy,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
        )
    }
    KkuPrimaryButton(
        label = "확인",
        onClick = onLookUp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        enabled = state.code.isNotEmpty(),
        loading = state.work == JoinWork.LookUp,
    )
}

@Composable
private fun ColumnScope.PreviewStep(
    state: AppointmentJoinUiState,
    preview: InvitePreview,
    onJoin: () -> Unit,
    onDecline: () -> Unit,
    onOpenAppointment: (Long) -> Unit,
    onHome: () -> Unit,
) {
    val joined = preview.myStatus == ParticipantStatus.JOINED
    val declined = preview.myStatus == ParticipantStatus.DECLINED
    val notice = closedNotice(preview.status)
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xl),
    ) {
        Box(Modifier.size(64.dp).background(KkuColors.MutedSurface, CircleShape))
        Text(
            when {
                joined -> "이미 참여 중인 약속이에요"
                declined -> "거절했던 약속이에요"
                else -> "약속에 초대받았어요"
            },
            Modifier.semantics { heading() },
            style = KkuText.ScreenTitle,
            textAlign = TextAlign.Center,
        )
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(KkuRadius.Card),
            border = BorderStroke(1.dp, KkuColors.Border),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(KkuSpacing.Xl), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md)) {
                Text(preview.title, style = KkuText.Section)
                KkuInfoRow("날짜", "${appointmentDate(preview.startsAt)} ${appointmentTime(preview.startsAt)}")
                preview.place?.takeIf { it.isNotBlank() }?.let { KkuInfoRow("장소", it) }
                ParticipantAvatars(preview.participantCount)
            }
        }
        // 이미 참여했으면 참여 안내 대신 끝난 약속 안내만 보여 줘요
        val caption = notice ?: when {
            joined -> null
            declined -> "마음이 바뀌었다면 지금 참여할 수 있어요.\n누가 몇 점을 골랐는지는 서로 보이지 않아요."
            else -> "참여하면 이 약속에 맞는 꾸밈 레벨을 알려 드려요.\n누가 몇 점을 골랐는지는 서로 보이지 않아요."
        }
        if (caption != null) {
            Text(
                caption,
                style = KkuText.Caption,
                color = if (notice != null) MaterialTheme.colorScheme.error else KkuColors.MutedText,
                textAlign = TextAlign.Center,
            )
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
    ) {
        if (joined) {
            KkuPrimaryButton("약속 보기", { onOpenAppointment(preview.id) }, Modifier.fillMaxWidth(), enabled = !state.busy)
        } else {
            KkuPrimaryButton(
                "참여하고 레벨 입력",
                onJoin,
                Modifier.fillMaxWidth(),
                enabled = preview.canJoin,
                loading = state.work == JoinWork.Join,
            )
            if (notice == null && !declined) {
                KkuSecondaryButton("거절", onDecline, Modifier.fillMaxWidth(), enabled = !state.busy)
            } else {
                KkuSecondaryButton("홈으로", onHome, Modifier.fillMaxWidth(), enabled = !state.busy)
            }
        }
    }
}

/** 참여자 수만큼(최대 3개) 겹친 빈 아바타. 참여 전이라 이름은 없어요. */
@Composable
private fun ParticipantAvatars(count: Int) {
    Row(
        Modifier.clearAndSetSemantics { contentDescription = "참여자 ${count}명" },
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
            val shades = listOf(KkuColors.Border, KkuColors.Hint, KkuColors.MutedSurface)
            repeat(count.coerceIn(1, shades.size)) { index ->
                Box(
                    Modifier.size(24.dp)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .padding(2.dp)
                        .background(shades[index], CircleShape),
                )
            }
        }
        Text("${count}명 참여 중", style = KkuText.BodySmall, color = KkuColors.SecondaryText)
    }
}

private val PreviewInvite = InvitePreview(
    id = 6, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
    place = "성수역 3번 출구", status = AppointmentStatus.COLLECTING, participantCount = 3,
)

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppointmentJoinCodePreview() {
    KkuTheme {
        AppointmentJoinScreen(AppointmentJoinUiState(code = "K7Q2"), {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppointmentJoinInvitePreview() {
    KkuTheme {
        AppointmentJoinScreen(
            AppointmentJoinUiState(code = "ABC123", preview = PreviewInvite), {}, {}, {}, {}, {}, {}, {}, {}, {},
        )
    }
}
