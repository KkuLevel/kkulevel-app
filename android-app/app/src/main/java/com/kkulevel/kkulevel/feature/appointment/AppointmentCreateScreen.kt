package com.kkulevel.kkulevel.feature.appointment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScaleRequiredDialog
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.navigation.AppointmentEntry
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import java.time.LocalDate
import java.time.LocalTime

/**
 * 04 약속 만들기
 *
 * MVP는 참여자를 고르지 않아요 (#183). 만들면 초대 코드가 생기고, 10 약속 상세에서 복사하거나 공유해요.
 * 만든 뒤에는 [KkuNavigator.afterAppointmentEntry]가 04-C(첫 약속이면)나 10으로 보내요.
 */
@Composable
fun AppointmentCreateRoute(
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: AppointmentCreateViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        navigator.showMessage(message)
        viewModel.onMessageShown()
    }
    LaunchedEffect(state.createdId) {
        val id = state.createdId ?: return@LaunchedEffect
        navigator.afterAppointmentEntry(id, AppointmentEntry.Created)
    }
    BackHandler(state.saving) {}
    AppointmentCreateScreen(
        state = state,
        today = viewModel.today,
        onFormChange = viewModel::onFormChange,
        onSubmit = viewModel::submit,
        onBack = navigator::back,
        onAssess = {
            viewModel.onScaleDialogClosed()
            // 07-B처럼 평가를 마치면 이 화면으로 돌아와서 입력한 내용이 그대로 남아 있어요
            navigator.open(KkuRoute.OnboardingRate(fromMyPage = true))
        },
        onDismissScale = viewModel::onScaleDialogClosed,
        modifier = modifier,
    )
}

@Composable
fun AppointmentCreateScreen(
    state: AppointmentCreateUiState,
    today: LocalDate,
    onFormChange: (AppointmentFormValue) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onAssess: () -> Unit,
    onDismissScale: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize()
            // 키보드가 올라오면 버튼이 키보드 위에 오게 해요. 시스템 바 높이는 바깥 padding에 이미 들어 있어요.
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.systemBars).only(WindowInsetsSides.Bottom)),
    ) {
        KkuScreenHeader("약속 만들기", onNavigate = if (state.saving) null else onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Lg),
        ) {
            AppointmentForm(
                value = state.form,
                onValueChange = onFormChange,
                today = today,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.saving,
            )
            Text(
                "약속을 만들면 초대 코드가 생겨요. 약속 화면에서 코드를 복사하거나 공유해 친구를 불러 주세요.",
                style = KkuText.Caption,
                color = KkuColors.MutedText,
            )
        }
        KkuPrimaryButton(
            label = "약속 만들기",
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Md),
            enabled = state.form.ready,
            loading = state.saving,
        )
    }
    if (state.needsScale) KkuScaleRequiredDialog(onDismiss = onDismissScale, onAssess = onAssess)
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppointmentCreateEmptyPreview() {
    KkuTheme {
        AppointmentCreateScreen(AppointmentCreateUiState(), LocalDate.of(2026, 12, 11), {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppointmentCreateFilledPreview() {
    val form = AppointmentFormValue("토요일 성수 브런치", LocalDate.of(2026, 12, 13), LocalTime.of(13, 0), "성수역 3번 출구")
    KkuTheme {
        AppointmentCreateScreen(AppointmentCreateUiState(form = form), LocalDate.of(2026, 12, 11), {}, {}, {}, {}, {})
    }
}
