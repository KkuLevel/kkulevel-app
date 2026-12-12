package com.kkulevel.kkulevel.feature.appointment

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuBottomSheet
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuConfirmDialog
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuInfoRow
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSecondaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuSectionHeading
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import com.kkulevel.kkulevel.navigation.KkuTab
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlinx.coroutines.launch

/**
 * 10 약속 상세
 *
 * 약속 정보, 초대 코드, 참여자 제출 여부를 보여 줘요. 레벨은 내 것만 보여요 (A-8).
 * [수정]·[약속 취소]는 만든 사람에게만 보여요 (A-3). 04 생성과 04-B 참여(이미 참여 중인 약속) 뒤에 여기로 와요.
 * 입력하지 않은 사람이 있어도, 만든 사람은 2명 이상 냈으면 [지금 결과 보기]로 결과를 낼 수 있어요 (C-2, #36).
 */
@Composable
fun AppointmentDetailRoute(
    appointmentId: Long,
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: AppointmentDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.load(appointmentId) }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        navigator.showMessage(message)
        viewModel.onMessageShown()
    }
    LaunchedEffect(state.resultReady) {
        if (!state.resultReady) return@LaunchedEffect
        viewModel.onResultOpened()
        // 06에서 뒤로 가면 결과가 나온 이 화면으로 돌아와요
        navigator.open(KkuRoute.Result(appointmentId))
    }
    AppointmentDetailScreen(
        state = state,
        today = viewModel.today,
        onBack = navigator::back,
        onRetry = viewModel::retry,
        onRefresh = viewModel::refresh,
        onStartEdit = viewModel::startEdit,
        onEditChange = viewModel::onEditChange,
        onDismissEdit = viewModel::dismissEdit,
        onSaveEdit = viewModel::saveEdit,
        onCopyCode = { code ->
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("초대 코드", code)))
                // Android 13부터는 시스템이 복사한 내용을 보여 줘서 앱은 따로 알리지 않아요
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) navigator.showMessage("초대 코드를 복사했어요")
            }
        },
        onShare = { text ->
            if (!context.shareInvite(text)) {
                scope.launch { navigator.showMessage("공유하지 못했어요. 코드를 복사해서 보내 주세요") }
            }
        },
        // 05는 이 화면 위에 열려요. 05에서 내면 05-B가 이 화면 위에 열려요
        onOpenLevel = { navigator.open(KkuRoute.LevelInput(appointmentId)) },
        onOpenResult = { navigator.open(KkuRoute.Result(appointmentId)) },
        onHome = { navigator.selectTab(KkuTab.Home) },
        onConfirmClose = viewModel::closeAppointment,
        onConfirmCancel = viewModel::cancelAppointment,
        modifier = modifier,
    )
}

/** OS 공유 시트(카톡·문자 등)로 초대 문구를 보내요. 시트를 열 앱이 없으면 false예요. */
private fun Context.shareInvite(text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "꾸레벨 약속 초대")
        .putExtra(Intent.EXTRA_TEXT, text)
    return try {
        startActivity(Intent.createChooser(send, "초대 코드 공유"))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private enum class DetailConfirm { Close, Cancel }

@Composable
fun AppointmentDetailScreen(
    state: AppointmentDetailUiState,
    today: LocalDate,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onStartEdit: () -> Unit,
    onEditChange: (AppointmentFormValue) -> Unit,
    onDismissEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShare: (String) -> Unit,
    onOpenLevel: () -> Unit,
    onOpenResult: () -> Unit,
    onHome: () -> Unit,
    onConfirmClose: () -> Unit,
    onConfirmCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirm by rememberSaveable { mutableStateOf<DetailConfirm?>(null) }
    Column(modifier.fillMaxSize()) {
        KkuScreenHeader(
            "약속 상세",
            onNavigate = onBack,
            actionLabel = if (state.canEdit) "수정" else null,
            onAction = onStartEdit,
        )
        val appointment = state.appointment
        when {
            appointment != null -> DetailContent(
                state = state,
                appointment = appointment,
                onRefresh = onRefresh,
                onCopyCode = onCopyCode,
                onShare = onShare,
                onOpenLevel = onOpenLevel,
                onOpenResult = onOpenResult,
                onHome = onHome,
                onClose = { confirm = DetailConfirm.Close },
                onCancel = { confirm = DetailConfirm.Cancel },
            )
            state.loading -> KkuLoadingState(Modifier.weight(1f))
            else -> KkuErrorState(state.loadError ?: "잠시 후 다시 시도해 주세요", onRetry, Modifier.weight(1f))
        }
    }
    when (confirm) {
        DetailConfirm.Close -> KkuConfirmDialog(
            title = "지금 결과를 낼까요?",
            message = state.closeMessage,
            confirmLabel = "결과 내기",
            onConfirm = {
                confirm = null
                onConfirmClose()
            },
            onDismiss = { confirm = null },
            cancelLabel = "그만두기",
        )
        DetailConfirm.Cancel -> KkuConfirmDialog(
            title = "약속을 취소할까요?",
            message = "참여자 모두의 약속 목록에서 사라지고, 되돌릴 수 없어요.",
            confirmLabel = "약속 취소",
            onConfirm = {
                confirm = null
                onConfirmCancel()
            },
            onDismiss = { confirm = null },
            cancelLabel = "그만두기",
            destructive = true,
        )
        null -> Unit
    }
    state.editForm?.let { form ->
        EditSheet(form, state, today, onEditChange, onDismissEdit, onSaveEdit)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.DetailContent(
    state: AppointmentDetailUiState,
    appointment: AppointmentDetail,
    onRefresh: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShare: (String) -> Unit,
    onOpenLevel: () -> Unit,
    onOpenResult: () -> Unit,
    onHome: () -> Unit,
    onClose: () -> Unit,
    onCancel: () -> Unit,
) {
    val names = participantNames(appointment.participants)
    PullToRefreshBox(state.refreshing, onRefresh, Modifier.weight(1f).fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        ) {
            Text(appointment.title, Modifier.semantics { heading() }, style = KkuText.ScreenTitle)
            Spacer(Modifier.height(KkuSpacing.Lg))
            Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                KkuInfoRow("날짜", "${appointmentDate(appointment.startsAt)} ${appointmentTime(appointment.startsAt)}")
                appointment.place?.takeIf { it.isNotBlank() }?.let { KkuInfoRow("장소", it) }
                closedNotice(appointment.status)?.let { KkuInfoRow("상태", it) }
            }
            if (state.showInvite) {
                Spacer(Modifier.height(KkuSpacing.Xl))
                InviteCodeCard(
                    code = appointment.inviteCode,
                    onCopy = { onCopyCode(appointment.inviteCode) },
                    onShare = { onShare(inviteShareText(appointment)) },
                )
            }
            Spacer(Modifier.height(KkuSpacing.Xl))
            KkuSectionHeading(
                "참여자 ${appointment.participantCount}",
                detail = "${appointment.submittedCount}/${appointment.participantCount} 입력 완료",
            )
            Spacer(Modifier.height(KkuSpacing.Xs))
            appointment.participants.forEachIndexed { index, participant ->
                ParticipantRow(
                    name = if (participant.isMe && participant.isCreator) "나 (만든 사람)" else names[index],
                    submitted = participant.submitted,
                    myLevel = if (participant.isMe) appointment.myLevel else null,
                )
                if (index < appointment.participants.lastIndex) HorizontalDivider(color = KkuColors.Divider)
            }
        }
    }
    val idle = state.pending == null
    Column(
        Modifier.fillMaxWidth().background(KkuColors.Surface)
            .padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
    ) {
        val full = Modifier.fillMaxWidth()
        when (appointment.status) {
            AppointmentStatus.COLLECTING ->
                if (state.mySubmitted) {
                    KkuSecondaryButton("내 레벨 다시 입력", onOpenLevel, full, enabled = idle)
                } else {
                    KkuPrimaryButton("레벨 입력하기", onOpenLevel, full, enabled = idle)
                }
            AppointmentStatus.RESULTED, AppointmentStatus.DONE ->
                KkuPrimaryButton("결과 보기", onOpenResult, full, enabled = idle)
            AppointmentStatus.CANCELLED -> KkuSecondaryButton("홈으로", onHome, full)
        }
        // Flutter처럼 보조 버튼이에요. 내가 아직 내지 않았으면 [레벨 입력하기]가 먼저예요
        if (state.canClose) KkuSecondaryButton("지금 결과 보기", onClose, full, enabled = idle)
        if (state.canCancel) {
            Box(full, contentAlignment = Alignment.Center) {
                TextButton(onCancel, enabled = idle) {
                    Text("약속 취소", style = KkuText.Label, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** 초대 코드와 [복사]·[공유]. 초대는 이 코드로만 해요 (N-2). */
@Composable
private fun InviteCodeCard(code: String, onCopy: () -> Unit, onShare: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KkuRadius.Card),
        color = KkuColors.SubtleSurface,
        border = BorderStroke(1.dp, KkuColors.Border),
    ) {
        Column(Modifier.padding(KkuSpacing.Xl), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
            Text("초대 코드", style = KkuText.Label, color = KkuColors.SecondaryText)
            Text(code, style = KkuText.Heading.copy(letterSpacing = 2.sp))
            Text(
                "코드를 보내면 홈 > + > 초대 코드로 입장에서 들어올 수 있어요",
                style = KkuText.Caption,
                color = KkuColors.MutedText,
            )
            Spacer(Modifier.height(KkuSpacing.Sm))
            Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md)) {
                KkuSecondaryButton("복사", onCopy, Modifier.weight(1f))
                KkuSecondaryButton("공유", onShare, Modifier.weight(1f))
            }
        }
    }
}

/** "나 (만든 사람)    [완료 · Lv 5]" / "민지    [대기]". 다른 사람의 레벨은 서버도 보내지 않아요 (A-8). */
@Composable
private fun ParticipantRow(name: String, submitted: Boolean, myLevel: Int?) {
    val status = when {
        !submitted -> "대기"
        myLevel != null -> "완료 · Lv $myLevel"
        else -> "완료"
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = KkuSpacing.Sm)
            .clearAndSetSemantics { contentDescription = "$name $status" },
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).background(KkuColors.MutedSurface, CircleShape))
        Text(name, Modifier.weight(1f), style = KkuText.Body)
        val colors = MaterialTheme.colorScheme
        Text(
            status,
            Modifier.background(if (submitted) colors.primary else KkuColors.MutedSurface, KkuRadius.Pill)
                .padding(horizontal = KkuSpacing.Smd, vertical = KkuSpacing.Xs),
            style = KkuText.Caption.copy(fontWeight = if (submitted) FontWeight.Bold else FontWeight.Normal),
            color = if (submitted) colors.onPrimary else KkuColors.SecondaryText,
        )
    }
}

/** [수정]: 04와 같은 입력 폼이에요. 오류는 시트가 스낵바를 가려서 시트 안에 보여 줘요. */
@Composable
private fun EditSheet(
    form: AppointmentFormValue,
    state: AppointmentDetailUiState,
    today: LocalDate,
    onEditChange: (AppointmentFormValue) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val saving = state.pending == AppointmentDetailAction.Save
    KkuBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("약속 수정", Modifier.semantics { heading() }, style = KkuText.Section)
            Spacer(Modifier.height(KkuSpacing.Xl))
            AppointmentForm(form, onEditChange, today, Modifier.fillMaxWidth(), enabled = !saving)
            state.editError?.let {
                Spacer(Modifier.height(KkuSpacing.Md))
                Text(it, style = KkuText.Caption, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(KkuSpacing.Xl))
            KkuPrimaryButton("저장", onSave, Modifier.fillMaxWidth(), enabled = state.canSave, loading = saving)
            Spacer(Modifier.height(KkuSpacing.Lg))
        }
    }
}

private val PreviewAppointment = AppointmentDetail(
    id = 2, title = "동아리 회식", startsAt = OffsetDateTime.parse("2026-11-12T19:00+09:00"),
    place = "흑석역 근처", status = AppointmentStatus.COLLECTING, inviteCode = "DNG24H", createdByMe = true,
    myLevel = 5, submittedCount = 3, participantCount = 5,
    participants = listOf(
        AppointmentParticipant(isMe = true, isCreator = true, submitted = true),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "지훈"),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "민지"),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = "서연"),
        AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = "도윤"),
    ),
)

@Composable
private fun PreviewScreen(state: AppointmentDetailUiState) {
    KkuTheme {
        AppointmentDetailScreen(
            state, LocalDate.of(2026, 11, 10), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 1000)
@Composable
private fun AppointmentDetailCreatorPreview() {
    PreviewScreen(AppointmentDetailUiState(appointment = PreviewAppointment, loading = false))
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppointmentDetailResultedPreview() {
    PreviewScreen(
        AppointmentDetailUiState(
            appointment = PreviewAppointment.copy(status = AppointmentStatus.RESULTED, createdByMe = false),
            loading = false,
        ),
    )
}
