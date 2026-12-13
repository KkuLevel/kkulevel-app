package com.kkulevel.kkulevel.feature.friends

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuColors

// 09 친구와 09-B 차단 목록이 같이 쓰는 행 모양이에요

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        fontSize = FriendsWireframeStyle.SectionSize,
        fontWeight = FontWeight.Medium,
        color = FriendsWireframeStyle.Gray,
        modifier = Modifier.padding(top = FriendsWireframeStyle.SectionTop, bottom = FriendsWireframeStyle.SectionBottom),
    )
}

@Composable
internal fun RowContent(
    name: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = FriendsWireframeStyle.RowHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FriendsWireframeStyle.RowGap),
    ) {
        Box(
            Modifier.size(FriendsWireframeStyle.AvatarSize).background(FriendsWireframeStyle.Avatar, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.symbol_person_24), null, tint = KkuColors.MutedText)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name,
                fontSize = FriendsWireframeStyle.NameSize,
                fontWeight = FontWeight.Medium,
                color = FriendsWireframeStyle.Text,
            )
            Text(subtitle, fontSize = FriendsWireframeStyle.SubtitleSize, color = FriendsWireframeStyle.Gray)
        }
        trailing()
    }
}

@Composable
internal fun RowDivider(show: Boolean) {
    if (show) HorizontalDivider(thickness = 1.dp, color = FriendsWireframeStyle.Divider)
}

/** 흰 바탕 또는 빨간 바탕 알약. [description]은 누가 대상인지 담아 읽어 줘요 */
@Composable
internal fun Pill(
    text: String,
    description: String,
    enabled: Boolean,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(FriendsWireframeStyle.PillRadius)
    // 생김새는 와이어프레임대로 두고 누르는 영역만 48dp로 넓혀요
    Box(
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .alpha(if (enabled) 1f else 0.5f)
                .clip(shape)
                .background(if (filled) FriendsWireframeStyle.Accent else FriendsWireframeStyle.Background)
                .then(if (filled) Modifier else Modifier.border(BorderStroke(1.dp, FriendsWireframeStyle.Border), shape))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(horizontal = FriendsWireframeStyle.PillPaddingH, vertical = FriendsWireframeStyle.PillPaddingV),
    ) {
        Text(
            text,
            fontSize = FriendsWireframeStyle.PillSize,
            fontWeight = FontWeight.Medium,
            color = if (filled) Color.White else FriendsWireframeStyle.Text,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** 오른쪽에 흰 알약 하나만 있는 행이에요. 보낸 요청의 [취소], 차단한 사람의 [해제]가 써요 */
@Composable
internal fun SinglePillRow(
    name: String,
    subtitle: String,
    pill: String,
    pillDescription: String,
    enabled: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Column {
        RowContent(name, subtitle) {
            Pill(pill, description = pillDescription, enabled = enabled, filled = false, onClick = onClick)
        }
        RowDivider(showDivider)
    }
}
