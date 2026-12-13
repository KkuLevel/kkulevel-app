package com.kkulevel.kkulevel.feature.notifications

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing

/**
 * 11 알림 목록의 Figma 와이어프레임 값이에요 (노드 107:962). 단위는 Figma px = dp, 글자 px = sp예요.
 *.
 */
internal object NotificationsWireframeStyle {
    val Background = KkuColors.Surface
    val Text = KkuColors.Text
    val TextRead = KkuColors.SecondaryText
    val TextGray = KkuColors.MutedText
    val Divider = KkuColors.Divider
    val Accent = KkuColors.Primary

    // 상단 바

    // 본문
    val BodyPadding = KkuSpacing.Screen
    val ListTopGap = 4.dp
    val RowVerticalPadding = 16.dp
    val RowGap = 12.dp
    val DotColumnWidth = 8.dp
    val DotColumnHeight = 15.dp
    val DotSize = 8.dp
    val DotTop = 7.dp
    val TextGap = 4.dp
    val BodyTextSize = 14.sp
    val TimeSize = 12.sp
}
