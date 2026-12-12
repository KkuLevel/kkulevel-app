package com.kkulevel.kkulevel.feature.settings.account

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

/** 12-B 비밀번호 변경. 저장에 성공하면 [onSaved]로 12에 돌아가요 */
@Composable
fun PasswordChangeRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PasswordChangeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            viewModel.onSavedHandled()
            onSaved()
        }
    }
    PasswordChangeScreen(
        uiState = uiState,
        onBack = onBack,
        onCurrentPasswordChange = viewModel::onCurrentPasswordChange,
        onNewPasswordChange = viewModel::onNewPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onSave = viewModel::onSave,
        onMessageShown = viewModel::onMessageShown,
        modifier = modifier,
    )
}

@Composable
fun PasswordChangeScreen(
    uiState: PasswordChangeUiState,
    onBack: () -> Unit,
    onCurrentPasswordChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSave: () -> Unit,
    onMessageShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hidden = PasswordVisualTransformation()
    val next = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)
    AccountFormFrame(
        title = stringResource(R.string.settings_change_password),
        onBack = onBack,
        saveEnabled = uiState.canSave,
        saving = uiState.saving,
        onSave = onSave,
        message = uiState.message,
        onMessageShown = onMessageShown,
        modifier = modifier,
    ) {
        KkuInput(
            label = stringResource(R.string.account_current_password),
            value = uiState.currentPassword,
            onValueChange = onCurrentPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.account_current_password),
            errorMessage = stringResource(R.string.account_wrong_password).takeIf { uiState.wrongPassword },
            enabled = !uiState.saving,
            keyboardOptions = next,
            visualTransformation = hidden,
            contentType = ContentType.Password,
        )
        AccountFieldGap()
        KkuInput(
            label = stringResource(R.string.account_new_password),
            value = uiState.newPassword,
            onValueChange = onNewPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.account_new_password),
            helper = stringResource(R.string.account_new_password_helper),
            errorMessage = uiState.newPasswordError?.let { stringResource(it.textRes()) },
            enabled = !uiState.saving,
            keyboardOptions = next,
            visualTransformation = hidden,
            contentType = ContentType.NewPassword,
        )
        AccountFieldGap()
        KkuInput(
            label = stringResource(R.string.account_confirm_password),
            value = uiState.confirmPassword,
            onValueChange = onConfirmPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.account_confirm_password_placeholder),
            errorMessage = stringResource(R.string.account_password_mismatch).takeIf { uiState.confirmMismatch },
            enabled = !uiState.saving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            visualTransformation = hidden,
            contentType = ContentType.NewPassword,
        )
        AccountNote(stringResource(R.string.account_password_note))
    }
}

@StringRes
private fun NewPasswordError.textRes(): Int =
    when (this) {
        NewPasswordError.LENGTH -> R.string.account_new_password_length
        NewPasswordError.MIX -> R.string.account_new_password_mix
        NewPasswordError.TOO_MANY_BYTES -> R.string.account_new_password_too_long
        NewPasswordError.SAME_AS_CURRENT -> R.string.account_new_password_same
    }

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun PasswordChangeScreenPreview() {
    KkuTheme {
        PasswordChangeScreen(
            uiState = PasswordChangeUiState(),
            onBack = {},
            onCurrentPasswordChange = {},
            onNewPasswordChange = {},
            onConfirmPasswordChange = {},
            onSave = {},
            onMessageShown = {},
        )
    }
}
