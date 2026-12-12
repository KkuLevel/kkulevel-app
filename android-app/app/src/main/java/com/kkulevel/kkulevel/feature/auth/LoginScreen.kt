package com.kkulevel.kkulevel.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.auth.ui.StandInPrimaryButton
import com.kkulevel.kkulevel.feature.auth.ui.StandInTextField

/** 01-A 로그인. [signIn]은 제공자 SDK 호출이에요 (Activity context가 필요해요). */
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    snackbar: SnackbarHostState,
    signIn: suspend (SocialProvider) -> SocialCredential,
    onNavigate: (AuthDestination) -> Unit,
    onSignup: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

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
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))
            Brand()
            Spacer(Modifier.height(36.dp))
            StandInTextField(
                label = "이메일",
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                placeholder = "name@example.com",
                error = state.emailError,
                enabled = !state.busy,
                keyboardType = KeyboardType.Email,
                contentType = ContentType.EmailAddress + ContentType.Username,
            )
            Spacer(Modifier.height(14.dp))
            StandInTextField(
                label = "비밀번호",
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                placeholder = "비밀번호 입력",
                enabled = !state.busy,
                password = true,
                imeAction = ImeAction.Done,
                onDone = viewModel::loginWithEmail,
                contentType = ContentType.Password,
            )
            Spacer(Modifier.height(24.dp))
            StandInPrimaryButton(
                text = "로그인",
                onClick = viewModel::loginWithEmail,
                enabled = state.canSubmitEmail,
                loading = state.pending == LoginMethod.Email,
            )
            TextButton(onClick = viewModel::onForgotPassword, enabled = !state.busy) {
                Text("비밀번호를 잊으셨나요?", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            OrDivider()
            Spacer(Modifier.height(18.dp))
            SocialProvider.entries.forEach { provider ->
                SocialLoginButton(
                    provider = provider,
                    onClick = { viewModel.loginWithSocial(provider) { signIn(provider) } },
                    enabled = !state.busy,
                    loading = state.pending == LoginMethod.Social(provider),
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(32.dp))
        }
        TextButton(onClick = onSignup, enabled = !state.busy, modifier = Modifier.padding(bottom = 12.dp)) {
            Text("아직 계정이 없나요?  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("회원가입", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SocialLoginButton(
    provider: SocialProvider,
    onClick: () -> Unit,
    enabled: Boolean,
    loading: Boolean,
) {
    val asset = when (provider) {
        SocialProvider.KAKAO -> R.drawable.sign_in_kakao
        SocialProvider.GOOGLE -> R.drawable.sign_in_google
    }
    Box(
        modifier = Modifier
            .width(180.dp)
            .height(48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${provider.label}로 계속하기" },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Image(painterResource(asset), contentDescription = null, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Brand() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // TODO(design): 로고가 나오면 이미지로 바꿔요
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("LOGO", style = MaterialTheme.typography.labelSmall)
        }
        Text("꾸레벨", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "만나는 사람끼리 꾸밈 정도를 맞춰요",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OrDivider() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            "또는",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}
