package com.kkulevel.kkulevel.feature.settings

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing

/** Figma 와이어프레임(12 설정 107:1004, 12-A 119:496, 12-B 119:570, 12-C 119:644) 값이에요 */
internal object SettingsWireframeStyle {
    val Background = KkuColors.Surface
    val Text = KkuColors.Text
    val Gray = KkuColors.MutedText
    val SecondaryText = KkuColors.SecondaryText
    val ReadOnlyField = KkuColors.MutedSurface
    val Divider = KkuColors.Divider
    val Accent = KkuColors.Primary
    val ToggleOff = KkuColors.Border
    val ToggleKnob = KkuColors.Surface

    val BodyPadding = KkuSpacing.Screen
    val SectionTop = 18.dp
    val SectionBottom = 4.dp
    val SectionLabelSize = 13.sp
    val RowHeight = 50.dp
    val RowTextSize = 15.sp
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
    val FieldHeight = KkuSize.Field
    val FieldRadius = KkuRadius.Field
    val FieldPadding = KkuSpacing.Lg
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
