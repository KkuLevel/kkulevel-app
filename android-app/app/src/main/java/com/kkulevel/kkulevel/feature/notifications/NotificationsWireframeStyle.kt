package com.kkulevel.kkulevel.feature.notifications

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 11 알림 목록의 Figma 와이어프레임 값이에요 (노드 107:962). 단위는 Figma px = dp, 글자 px = sp예요.
 * #188 토큰이 들어오면 바꾼다.
 */
internal object NotificationsWireframeStyle {
    val Background = Color(0xFFFFFFFF)
    val Text = Color(0xFF222222)
    val TextRead = Color(0xFF3F3F3F)
    val TextGray = Color(0xFF929292)
    val MarkAllRead = Color(0xFF6A6A6A)
    val Divider = Color(0xFFEBEBEB)
    val Accent = Color(0xFFFF385C)

    // 상단 바
    val NavBarHeight = 52.dp
    val NavBarPadding = 16.dp
    val NavTouchSize = 48.dp
    val NavBarGap = 8.dp
    val TitleSize = 17.sp
    val MarkAllReadSize = 15.sp

    // 본문
    val BodyPadding = 24.dp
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
