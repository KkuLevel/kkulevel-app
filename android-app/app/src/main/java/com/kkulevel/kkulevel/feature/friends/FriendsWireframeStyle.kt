package com.kkulevel.kkulevel.feature.friends

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Figma 와이어프레임(09 친구 107:850, 09-B 차단 목록 119:423) 값. #188 토큰이 들어오면 바꾼다 */
internal object FriendsWireframeStyle {
    val Background = Color(0xFFFFFFFF)
    val Text = Color(0xFF222222)
    val TextSub = Color(0xFF3F3F3F)
    val Gray = Color(0xFF929292)
    val Divider = Color(0xFFEBEBEB)
    val Border = Color(0xFFDDDDDD)
    val Accent = Color(0xFFFF385C)
    val Avatar = Color(0xFFEBEBEB)
    val EmptyBox = Color(0xFFF2F2F2)

    val BodyPadding = 24.dp
    val HeaderHeight = 56.dp
    val SearchHeight = 52.dp
    val SearchRadius = 8.dp
    val SearchPadding = 16.dp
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

    // 09-B 상단 바는 12 설정과 같아요
    val NavBarHeight = 52.dp
    val NavBarPadding = 16.dp
    val NavBarGap = 8.dp
    val BackArrowWidth = 22.dp
    val BackArrowHeight = 14.dp
    val BackArrowHead = 6.dp
    val BackArrowStroke = 1.6.dp
    val NoticeTop = 16.dp
    val EmptyBoxRadius = 14.dp
    val EmptyBoxPaddingV = 24.dp
    val EmptyBoxPaddingH = 16.dp
    val EmptyBoxGap = 6.dp

    /** 와이어프레임보다 작은 버튼도 누르는 영역은 이만큼 둬요 */
    val MinTouch = 48.dp

    val TitleSize = 22.sp
    val AddSize = 15.sp
    val SearchTextSize = 15.sp
    val SectionSize = 13.sp
    val NameSize = 15.sp
    val SubtitleSize = 12.sp
    val PillSize = 12.sp
    val MoreSize = 16.sp
    val LinkTextSize = 15.sp
    val ChevronSize = 18.sp
    val NavTitleSize = 17.sp
    val NoticeSize = 13.sp
    val NoticeLineHeight = 1.6.em
    val EmptyTitleSize = 15.sp
    val EmptyBodySize = 13.sp
}
