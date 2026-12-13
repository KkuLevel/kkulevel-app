package com.kkulevel.kkulevel.feature.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuInput
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.feature.auth.ui.AgeConfirmRow
import com.kkulevel.kkulevel.feature.auth.ui.TermsAgreeRow

/** 01-B 이메일 회원가입. 가입하면 바로 로그인한 상태로 02-0에 가요. */
@Composable
fun SignupScreen(
    viewModel: SignupViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onNavigate: (AuthDestination) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
        KkuScreenHeader("회원가입", onNavigate = if (state.saving) null else onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KkuSpacing.Screen),
        ) {
            Spacer(Modifier.height(12.dp))
            Text("계정을 만들어 주세요", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("가입 후 기준 착장 평가(약 1분)가 이어져요", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            KkuInput(
                label = "이메일",
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                placeholder = "name@example.com",
                errorMessage = state.emailError,
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                contentType = ContentType.EmailAddress + ContentType.NewUsername,
            )
            Spacer(Modifier.height(KkuSpacing.Lg))
            KkuInput(
                label = "비밀번호",
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                placeholder = "비밀번호 입력",
                helper = "8~64자로 영문과 숫자를 섞어 주세요",
                errorMessage = state.passwordError,
                enabled = !state.saving,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                contentType = ContentType.NewPassword,
            )
            Spacer(Modifier.height(KkuSpacing.Lg))
            KkuInput(
                label = "비밀번호 확인",
                value = state.passwordConfirm,
                onValueChange = viewModel::onPasswordConfirmChange,
                placeholder = "한 번 더 입력",
                errorMessage = state.confirmError,
                enabled = !state.saving,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                contentType = ContentType.NewPassword,
            )
            Spacer(Modifier.height(KkuSpacing.Lg))
            KkuInput(
                label = "닉네임",
                value = state.nickname,
                onValueChange = viewModel::onNicknameChange,
                placeholder = "예: 꾸밈초보",
                helper = "약속에 초대된 친구에게 보이는 이름이에요 (2~10자)",
                errorMessage = state.nicknameError,
                enabled = !state.saving,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
            )
            Spacer(Modifier.height(16.dp))
            TermsAgreeRow(state.agreed, viewModel::onAgreedChange, enabled = !state.saving)
            AgeConfirmRow(state.ageConfirmed, viewModel::onAgeConfirmedChange, enabled = !state.saving)
            Spacer(Modifier.height(32.dp))
        }
        KkuPrimaryButton(
            label = "가입하고 기준 착장 평가 시작",
            onClick = viewModel::submit,
            enabled = state.canSubmit,
            loading = state.saving,
            modifier = Modifier.fillMaxWidth().padding(horizontal = KkuSpacing.Screen, vertical = KkuSpacing.Lg),
        )
    }
}
