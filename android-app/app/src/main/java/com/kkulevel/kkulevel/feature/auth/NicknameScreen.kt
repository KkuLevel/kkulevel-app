package com.kkulevel.kkulevel.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuInput
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.feature.auth.ui.AgeConfirmRow
import com.kkulevel.kkulevel.feature.auth.ui.TermsAgreeRow

/** 01-C 닉네임 설정. 소셜로 처음 들어온 사람이 거쳐요. [provider]가 없으면 뱃지를 숨겨요. */
@Composable
fun NicknameScreen(
    viewModel: NicknameViewModel,
    snackbar: SnackbarHostState,
    provider: SocialProvider?,
    onNavigate: (AuthDestination) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler { viewModel.onBackBlocked() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.onMessageShown()
        }
    }
    LaunchedEffect(state.destination) {
        state.destination?.let {
            viewModel.onNavigated()
            onNavigate(it)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KkuSpacing.Screen),
        ) {
            Spacer(Modifier.height(40.dp))
            if (provider != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(percent = 50)) {
                    Text(
                        "${provider.label}로 가입 중",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Text("닉네임만 정하면 끝나요", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("약속에 초대된 친구에게 이 이름으로 보여요", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            KkuInput(
                label = "닉네임",
                value = state.nickname,
                onValueChange = viewModel::onNicknameChange,
                placeholder = "예: 꾸밈초보",
                helper = "2~10자, 나중에 마이페이지에서 바꿀 수 있어요",
                errorMessage = state.nicknameError,
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
            )
            Spacer(Modifier.height(16.dp))
            TermsAgreeRow(state.agreed, viewModel::onAgreedChange, enabled = !state.saving)
            AgeConfirmRow(state.ageConfirmed, viewModel::onAgeConfirmedChange, enabled = !state.saving)
        }
        KkuPrimaryButton(
            label = "다음",
            onClick = viewModel::submit,
            enabled = state.canSubmit,
            loading = state.saving,
            modifier = Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Lg),
        )
    }
}
