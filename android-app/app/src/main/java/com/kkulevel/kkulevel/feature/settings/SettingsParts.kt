package com.kkulevel.kkulevel.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.feature.settings.SettingsWireframeStyle as Style

/**
 * 12와 12-A·12-B·12-C가 같이 쓰는 상단 바예요.
 * 아이콘 의존성(material-icons)이 없어서 글자 화살표로 그려요. 공통 상단 바(#194)가 오면 바뀌어요
 */
@Composable
internal fun SettingsNavBar(
    title: String,
    onBack: () -> Unit,
) {
    val backLabel = stringResource(R.string.settings_back)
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
            Text(title, style = settingsTextStyle(Style.NavTitleSize, FontWeight.Bold, Style.Text))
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
internal fun SettingsLoadFailed(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.settings_load_failed),
) {
    Column(modifier.padding(Style.BodyPadding), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            message,
            style = settingsTextStyle(Style.RowTextSize, FontWeight.Normal, Style.Text),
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

/** 와이어프레임 서체(Noto Sans KR)에 크기·굵기·색만 바꿔요. 줄 높이는 서체 기본값이에요 */
internal fun settingsTextStyle(
    size: TextUnit,
    weight: FontWeight,
    color: Color,
): TextStyle = KkuText.Body.copy(fontSize = size, fontWeight = weight, color = color, lineHeight = TextUnit.Unspecified)
