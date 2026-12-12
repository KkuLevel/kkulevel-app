package com.kkulevel.kkulevel.feature.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Figma 와이어프레임(12 설정 107:1004, 12-A 119:496, 12-B 119:570, 12-C 119:644) 값이에요. #188 토큰이 들어오면 바꾼다 */
internal object SettingsWireframeStyle {
    val Background = Color(0xFFFFFFFF)
    val Text = Color(0xFF222222)
    val Gray = Color(0xFF929292)
    val SecondaryText = Color(0xFF3F3F3F)
    val ReadOnlyField = Color(0xFFF2F2F2)
    val Divider = Color(0xFFEBEBEB)
    val Accent = Color(0xFFFF385C)
    val ToggleOff = Color(0xFFDDDDDD)
    val ToggleKnob = Color(0xFFFFFFFF)

    val NavBarHeight = 52.dp
    val NavBarPadding = 16.dp
    val NavBarGap = 8.dp
    val NavTitleSize = 17.sp

    val BodyPadding = 24.dp
    val SectionTop = 18.dp
    val SectionBottom = 4.dp
    val SectionLabelSize = 13.sp
    val RowHeight = 50.dp
    val RowTextSize = 15.sp
    val ChevronSize = 18.sp
    val VersionSize = 14.sp
    val DividerThickness = 1.dp

    val ToggleWidth = 46.dp
    val ToggleHeight = 28.dp
    val ToggleRadius = 14.dp
    val KnobSize = 22.dp
    val KnobCenterOff = 14.dp
    val KnobCenterOn = 32.dp

    // 12-A·12-B 입력 화면
    val FormTop = 20.dp
    val FieldGap = 20.dp
    val FieldLabelGap = 6.dp
    val FieldHeight = 52.dp
    val FieldRadius = 8.dp
    val FieldPadding = 16.dp
    val FieldTextSize = 15.sp
    val NoteTop = 16.dp
    val NoteSize = 13.sp
    val ButtonBottom = 24.dp
    val LoadingTop = 48.dp

    // 12-C 약관·방침 본문
    val DocTop = 16.dp
    val DocEffectiveSize = 12.sp
    val DocHeadingSize = 15.sp
    val DocBodySize = 14.sp
    val DocLineHeight = 1.6f
    val DocHeadingTop = 20.dp
    val DocHeadingBottom = 8.dp
    val DocEffectiveBottom = 16.dp
    val DocBlockGap = 8.dp
    val DocListGap = 4.dp
    val DocMarkerGap = 6.dp
    val DocBottom = 32.dp
}
