package com.kkulevel.kkulevel.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuText

@Composable
internal fun SettingsNavBar(title: String, onBack: () -> Unit) {
    KkuScreenHeader(title, onNavigate = onBack)
}

@Composable
internal fun SettingsLoadFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.settings_load_failed),
) {
    KkuErrorState(message, onRetry, modifier)
}

/** 와이어프레임 서체(Noto Sans KR)에 크기·굵기·색만 바꿔요. 줄 높이는 서체 기본값이에요 */
internal fun settingsTextStyle(
    size: TextUnit,
    weight: FontWeight,
    color: Color,
): TextStyle = KkuText.Body.copy(fontSize = size, fontWeight = weight, color = color, lineHeight = TextUnit.Unspecified)
