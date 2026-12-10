package com.kkulevel.kkulevel.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.settings.data.NotificationKey

/** 내비게이션이 부르는 진입점이에요. 이메일·비밀번호 변경과 약관 화면은 아직 없어서 이동 콜백만 받아요 */
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onChangePassword: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        versionName = BuildConfig.VERSION_NAME,
        onBack = onBack,
        onToggle = viewModel::onToggle,
        onRetry = viewModel::load,
        onMessageShown = viewModel::onMessageShown,
        onChangeEmail = onChangeEmail,
        onChangePassword = onChangePassword,
        onOpenTerms = onOpenTerms,
        onOpenPrivacy = onOpenPrivacy,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    versionName: String,
    onBack: () -> Unit,
    onToggle: (NotificationKey, Boolean) -> Unit,
    onRetry: () -> Unit,
    onMessageShown: () -> Unit,
    onChangeEmail: () -> Unit,
    onChangePassword: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = uiState.message?.let { stringResource(it.textRes()) }
    LaunchedEffect(uiState.message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    // 아이콘 의존성(material-icons)이 없어서 글자 화살표로 그려요. 공통 상단 바(#194)가 오면 바뀌어요
                    val backLabel = stringResource(R.string.settings_back)
                    IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = backLabel }) {
                        Text("←", style = MaterialTheme.typography.titleLarge)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.loadFailed -> LoadFailed(onRetry, Modifier.align(Alignment.Center))
                else ->
                SettingsContent(
                    uiState = uiState,
                    versionName = versionName,
                    onToggle = onToggle,
                    onChangeEmail = onChangeEmail,
                    onChangePassword = onChangePassword,
                    onOpenTerms = onOpenTerms,
                    onOpenPrivacy = onOpenPrivacy,
                )
            }
        }
    }
}

@Composable
private fun LoadFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.settings_load_failed), textAlign = TextAlign.Center)
        Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) {
            Text(stringResource(R.string.settings_retry))
        }
    }
}

@Composable
private fun SettingsContent(
    uiState: SettingsUiState,
    versionName: String,
    onToggle: (NotificationKey, Boolean) -> Unit,
    onChangeEmail: () -> Unit,
    onChangePassword: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        SectionLabel(R.string.settings_section_notifications)
        val toggles =
            listOf(
                NotificationKey.APPOINTMENT_INVITE to R.string.settings_notification_appointment_invite,
                NotificationKey.RESULT to R.string.settings_notification_result,
                NotificationKey.FEEDBACK_REQUEST to R.string.settings_notification_feedback_request,
                NotificationKey.MARKETING to R.string.settings_notification_marketing,
            )
        toggles.forEachIndexed { index, (key, label) ->
            if (index > 0) HorizontalDivider()
            ToggleRow(label, uiState.notifications[key], enabled = key !in uiState.pendingKeys) { onToggle(key, it) }
        }

        if (uiState.showAccountSection) {
            SectionLabel(R.string.settings_section_account)
            NavigationRow(R.string.settings_change_email, onChangeEmail)
            HorizontalDivider()
            NavigationRow(R.string.settings_change_password, onChangePassword)
        }

        SectionLabel(R.string.settings_section_info)
        NavigationRow(R.string.settings_terms, onOpenTerms)
        HorizontalDivider()
        NavigationRow(R.string.settings_privacy, onOpenPrivacy)
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 50.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.settings_version), style = MaterialTheme.typography.bodyLarge)
            Text(
                versionName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionLabel(
    @StringRes text: Int,
) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun ToggleRow(
    @StringRes label: Int,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun NavigationRow(
    @StringRes label: Int,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@StringRes
private fun SettingsMessage.textRes(): Int =
    when (this) {
        SettingsMessage.TOGGLE_FAILED -> R.string.settings_toggle_failed
    }

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    MaterialTheme {
        SettingsScreen(
            uiState = SettingsUiState(isLoading = false, showAccountSection = true),
            versionName = "1.0.0",
            onBack = {},
            onToggle = { _, _ -> },
            onRetry = {},
            onMessageShown = {},
            onChangeEmail = {},
            onChangePassword = {},
            onOpenTerms = {},
            onOpenPrivacy = {},
        )
    }
}
