package com.kkulevel.kkulevel.feature.friends

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing

/** Figma 와이어프레임(09 친구 107:850, 09-B 차단 목록 119:423) 값 */
internal object FriendsWireframeStyle {
    val Background = KkuColors.Surface
    val Text = KkuColors.Text
    val TextSub = KkuColors.SecondaryText
    val Gray = KkuColors.MutedText
    val Divider = KkuColors.Divider
    val Border = KkuColors.Border
    val Accent = KkuColors.Primary
    val Avatar = KkuColors.Divider
    val EmptyBox = KkuColors.MutedSurface

    val BodyPadding = KkuSpacing.Screen
    val SectionTop = 18.dp
    val SectionBottom = 4.dp
    val RowHeight = 60.dp
    val RowGap = 12.dp
    val AvatarSize = 40.dp
    val PillRadius = 16.dp
    val PillPaddingH = 12.dp
    val PillPaddingV = 6.dp
    val PillGap = 12.dp
    val LinkRowHeight = 50.dp

    val NoticeTop = 16.dp
    val EmptyBoxRadius = 14.dp
    val EmptyBoxPaddingV = 24.dp
    val EmptyBoxPaddingH = 16.dp
    val EmptyBoxGap = 6.dp

    /** 와이어프레임보다 작은 버튼도 누르는 영역은 이만큼 둬요 */
    val MinTouch = 48.dp

    val SectionSize = 13.sp
    val NameSize = 15.sp
    val SubtitleSize = 12.sp
    val PillSize = 12.sp
    val MoreSize = 16.sp
    val LinkTextSize = 15.sp
    val NoticeSize = 13.sp
    val NoticeLineHeight = 1.6.em
    val EmptyTitleSize = 15.sp
    val EmptyBodySize = 13.sp
}
