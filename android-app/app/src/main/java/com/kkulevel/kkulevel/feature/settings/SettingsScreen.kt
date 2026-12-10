package com.kkulevel.kkulevel.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.BuildConfig
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.settings.SettingsWireframeStyle as Style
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
            NavBar(onBack)
            Box(Modifier.fillMaxSize()) {
                when {
                    uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Style.Accent)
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
}

/** 아이콘 의존성(material-icons)이 없어서 글자 화살표로 그려요. 공통 상단 바(#194)가 오면 바뀌어요 */
@Composable
private fun NavBar(onBack: () -> Unit) {
    val backLabel = stringResource(R.string.settings_back)
    val title = stringResource(R.string.settings_title)
    Row(
        Modifier.fillMaxWidth().height(Style.NavBarHeight).padding(horizontal = Style.NavBarPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 화살표와 제목을 한 덩어리로 눌러요. 글자 위치는 와이어프레임대로 두고 누르는 높이는 48dp를 지켜요
        Row(
            Modifier
                .height(48.dp)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics(mergeDescendants = true) { contentDescription = "$backLabel, $title" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Style.NavBarGap),
        ) {
            BackArrow()
            Text(title, style = textStyle(Style.NavTitleSize, FontWeight.Bold, Style.Text))
        }
    }
}

/** 와이어프레임의 "←"(Noto Sans KR 22sp)와 같은 크기로 그려요. 기기 기본 서체의 화살표는 더 작아요 */
@Composable
private fun BackArrow() {
    Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
        val stroke = 1.6.dp.toPx()
        val midY = size.height / 2
        val head = 6.dp.toPx()
        drawLine(Style.Text, Offset(0f, midY), Offset(size.width, midY), stroke, StrokeCap.Round)
        drawLine(Style.Text, Offset(0f, midY), Offset(head, midY - head), stroke, StrokeCap.Round)
        drawLine(Style.Text, Offset(0f, midY), Offset(head, midY + head), stroke, StrokeCap.Round)
    }
}

@Composable
private fun LoadFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(Style.BodyPadding), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.settings_load_failed),
            style = textStyle(Style.RowTextSize, FontWeight.Normal, Style.Text),
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.padding(top = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Style.Accent, contentColor = Style.Background),
        ) {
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
            .padding(horizontal = Style.BodyPadding),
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
            Text(versionName, style = textStyle(Style.VersionSize, FontWeight.Normal, Style.Gray))
        }
    }
}

@Composable
private fun SectionLabel(
    @StringRes text: Int,
) {
    Text(
        stringResource(text),
        style = textStyle(Style.SectionLabelSize, FontWeight.Medium, Style.Gray),
        modifier = Modifier.padding(top = Style.SectionTop, bottom = Style.SectionBottom),
    )
}

/** 높이 50dp 행. 구분선은 행 맨 아래에 그려요 */
@Composable
private fun RowFrame(
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().height(Style.RowHeight)) {
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) { content() }
        if (showDivider) Box(Modifier.fillMaxWidth().height(Style.DividerThickness).background(Style.Divider))
    }
}

@Composable
private fun RowLabel(
    @StringRes label: Int,
) {
    Text(stringResource(label), style = textStyle(Style.RowTextSize, FontWeight.Normal, Style.Text))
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
        Text("›", style = textStyle(Style.ChevronSize, FontWeight.Normal, Style.Gray))
    }
}

private fun textStyle(
    size: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight,
    color: androidx.compose.ui.graphics.Color,
) = TextStyle(fontSize = size, fontWeight = weight, color = color)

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
