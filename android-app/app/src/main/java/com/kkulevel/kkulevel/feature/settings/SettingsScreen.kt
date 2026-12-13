package com.kkulevel.kkulevel.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.feature.settings.SettingsWireframeStyle as Style
import com.kkulevel.kkulevel.feature.settings.data.NotificationKey

/** 내비게이션이 부르는 진입점이에요. 12-A·12-B·12-C로는 이동 콜백만 받아요 */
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
        containerColor = Style.Background,
        contentColor = Style.Text,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(data, containerColor = Style.Background, contentColor = Style.Text)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SettingsNavBar(stringResource(R.string.settings_title), onBack)
            Box(Modifier.fillMaxSize()) {
                when {
                    uiState.isLoading -> KkuLoadingState()
                    uiState.loadFailed -> SettingsLoadFailed(onRetry, Modifier.align(Alignment.Center))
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
            .padding(horizontal = Style.BodyPadding),
    ) {
        SectionLabel(R.string.settings_section_notifications)
        val toggles = NotificationKey.entries.map { it to it.labelRes() }
        toggles.forEachIndexed { index, (key, label) ->
            ToggleRow(
                label = label,
                checked = uiState.notifications[key],
                enabled = key !in uiState.pendingKeys,
                showDivider = index < toggles.lastIndex,
            ) { onToggle(key, it) }
        }

        if (uiState.showAccountSection) {
            SectionLabel(R.string.settings_section_account)
            NavigationRow(R.string.settings_change_email, showDivider = true, onClick = onChangeEmail)
            NavigationRow(R.string.settings_change_password, showDivider = false, onClick = onChangePassword)
        }

        SectionLabel(R.string.settings_section_info)
        NavigationRow(R.string.settings_terms, showDivider = true, onClick = onOpenTerms)
        NavigationRow(R.string.settings_privacy, showDivider = true, onClick = onOpenPrivacy)
        RowFrame(showDivider = false) {
            RowLabel(R.string.settings_version)
            Text(versionName, style = settingsTextStyle(Style.VersionSize, FontWeight.Normal, Style.Gray))
        }
    }
}

@StringRes
private fun NotificationKey.labelRes(): Int =
    when (this) {
        NotificationKey.SUBMITTED -> R.string.settings_notification_submitted
        NotificationKey.RESULT -> R.string.settings_notification_result
        NotificationKey.FEEDBACK_REQUEST -> R.string.settings_notification_feedback_request
        NotificationKey.FRIEND_REQUEST -> R.string.settings_notification_friend_request
    }

@Composable
private fun SectionLabel(
    @StringRes text: Int,
) {
    Text(
        stringResource(text),
        style = settingsTextStyle(Style.SectionLabelSize, FontWeight.Medium, Style.Gray),
        modifier = Modifier.padding(top = Style.SectionTop, bottom = Style.SectionBottom),
    )
}

/** 최소 높이 50dp 행. 구분선은 행 맨 아래에 그려요 */
@Composable
private fun RowFrame(
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = Style.RowHeight).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) { content() }
        if (showDivider) Box(Modifier.fillMaxWidth().height(Style.DividerThickness).background(Style.Divider))
    }
}

@Composable
private fun RowScope.RowLabel(
    @StringRes label: Int,
) {
    Text(stringResource(label), Modifier.weight(1f), style = settingsTextStyle(Style.RowTextSize, FontWeight.Normal, Style.Text))
}

@Composable
private fun ToggleRow(
    @StringRes label: Int,
    checked: Boolean,
    enabled: Boolean,
    showDivider: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    RowFrame(
        showDivider = showDivider,
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        RowLabel(label)
        WireframeToggle(checked)
    }
}

/** Material Switch 대신 와이어프레임 꼴(46x28, 흰 원 22)로 그려요. 누르기는 줄 전체가 받아요 */
@Composable
private fun WireframeToggle(checked: Boolean) {
    val knobCenter = if (checked) Style.KnobCenterOn else Style.KnobCenterOff
    Box(
        Modifier
            .size(Style.ToggleWidth, Style.ToggleHeight)
            .clip(RoundedCornerShape(Style.ToggleRadius))
            .background(if (checked) Style.Accent else Style.ToggleOff),
    ) {
        Box(
            Modifier
                .offset(x = knobCenter - Style.KnobSize / 2, y = (Style.ToggleHeight - Style.KnobSize) / 2)
                .size(Style.KnobSize)
                .clip(CircleShape)
                .background(Style.ToggleKnob),
        )
    }
}

@Composable
private fun NavigationRow(
    @StringRes label: Int,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    RowFrame(showDivider = showDivider, modifier = Modifier.clickable(role = Role.Button, onClick = onClick)) {
        RowLabel(label)
        Icon(painterResource(R.drawable.symbol_chevron_right_24), null, tint = Style.Gray)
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
