package com.kkulevel.kkulevel.feature.settings.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuInput
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.feature.settings.SettingsLoadFailed
import com.kkulevel.kkulevel.feature.settings.SettingsWireframeStyle as Style

/** 12-A 이메일 변경. 저장에 성공하면 [onSaved]로 12에 돌아가요 */
@Composable
fun EmailChangeRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EmailChangeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            viewModel.onSavedHandled()
            onSaved()
        }
    }
    EmailChangeScreen(
        uiState = uiState,
        onBack = onBack,
        onNewEmailChange = viewModel::onNewEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSave = viewModel::onSave,
        onRetry = viewModel::load,
        onMessageShown = viewModel::onMessageShown,
        modifier = modifier,
    )
}

@Composable
fun EmailChangeScreen(
    uiState: EmailChangeUiState,
    onBack: () -> Unit,
    onNewEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AccountFormFrame(
        title = stringResource(R.string.settings_change_email),
        onBack = onBack,
        saveEnabled = uiState.canSave,
        saving = uiState.saving,
        onSave = onSave,
        message = uiState.message,
        onMessageShown = onMessageShown,
        modifier = modifier,
    ) {
        when {
            uiState.isLoading ->
                Box(Modifier.fillMaxWidth().padding(top = Style.LoadingTop), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Style.Accent)
                }

            uiState.loadFailed ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SettingsLoadFailed(onRetry, message = stringResource(R.string.account_email_load_failed))
                }

            else -> {
                AccountReadOnlyField(stringResource(R.string.account_current_email), uiState.currentEmail)
                AccountFieldGap()
                KkuInput(
                    label = stringResource(R.string.account_new_email),
                    value = uiState.newEmail,
                    onValueChange = onNewEmailChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = stringResource(R.string.account_new_email_placeholder),
                    helper = stringResource(R.string.account_new_email_helper),
                    errorMessage = stringResource(R.string.account_email_taken).takeIf { uiState.emailTaken },
                    enabled = !uiState.saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    contentType = ContentType.EmailAddress + ContentType.NewUsername,
                )
                AccountFieldGap()
                KkuInput(
                    label = stringResource(R.string.account_password_check),
                    value = uiState.password,
                    onValueChange = onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = stringResource(R.string.account_current_password),
                    helper = stringResource(R.string.account_password_check_helper),
                    errorMessage = stringResource(R.string.account_wrong_password).takeIf { uiState.wrongPassword },
                    enabled = !uiState.saving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    visualTransformation = PasswordVisualTransformation(),
                    contentType = ContentType.Password,
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun EmailChangeScreenPreview() {
    KkuTheme {
        EmailChangeScreen(
            uiState = EmailChangeUiState(isLoading = false, currentEmail = "minji@example.com"),
            onBack = {},
            onNewEmailChange = {},
            onPasswordChange = {},
            onSave = {},
            onRetry = {},
            onMessageShown = {},
        )
    }
}
