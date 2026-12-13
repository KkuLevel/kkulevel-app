package com.kkulevel.kkulevel.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme

@Composable
fun KkuInfoPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.background(KkuColors.MutedSurface, KkuRadius.Pill)
            .padding(horizontal = KkuSpacing.Smd, vertical = KkuSpacing.Xs),
        style = KkuText.Caption,
        color = KkuColors.SecondaryText,
    )
}

@Composable
fun KkuAppointmentSummary(title: String, detail: String?, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(KkuColors.MutedSurface, RoundedCornerShape(KkuRadius.Field))
            .padding(horizontal = 14.dp, vertical = KkuSpacing.Smd),
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = KkuText.CardTitle.copy(fontSize = 13.sp, lineHeight = 19.sp),
        )
        if (!detail.isNullOrBlank()) {
            Text(
                detail, style = KkuText.BodySmall, color = KkuColors.MutedText,
                modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun KkuInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(KkuSize.IconSmall), KkuColors.MutedText)
        Text(label, modifier = Modifier.weight(1f), style = KkuText.Label, color = KkuColors.MutedText)
        Text(value, modifier = Modifier.weight(2f), style = KkuText.Body)
    }
}

enum class KkuScoreOrientation { Horizontal, Vertical }

@Composable
fun KkuScore(
    level: Int?,
    description: String?,
    orientation: KkuScoreOrientation,
    modifier: Modifier = Modifier,
) {
    if (orientation == KkuScoreOrientation.Vertical) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
                KkuScoreValue(level, vertical = true)
            }
            if (description != null) Text(description, style = KkuText.Label, color = KkuColors.MutedText)
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm), verticalAlignment = Alignment.CenterVertically) {
            KkuScoreValue(level, vertical = false)
            if (description != null) Text("· $description", style = KkuText.Label, color = KkuColors.MutedText)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.KkuScoreValue(level: Int?, vertical: Boolean) {
    Text(
        level?.toString() ?: "–",
        Modifier.alignByBaseline(),
        style = KkuText.Score.copy(fontSize = if (vertical) 40.sp else 36.sp, lineHeight = 48.sp),
    )
    Text("/ 5", Modifier.alignByBaseline(), style = KkuText.Body, color = KkuColors.Hint)
}

@Composable
fun KkuDoneIcon(modifier: Modifier = Modifier, large: Boolean = false) {
    Box(
        modifier.size(if (large) 64.dp else KkuSize.Fab)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.symbol_check_24),
            contentDescription = "완료",
            modifier = Modifier.size(if (large) 32.dp else KkuSize.Icon),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun KkuContentElementsPreview() {
    KkuTheme {
        Column(
            Modifier.padding(KkuSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
        ) {
            KkuAppointmentSummary("토요일 성수 브런치", "나는 Lv 4로 감")
            KkuInfoPill("참여자 3명")
            KkuInfoRow("장소", "성수역 3번 출구")
            KkuScore(3, levelLabel(3), KkuScoreOrientation.Horizontal)
            KkuScore(4, levelLabel(4), KkuScoreOrientation.Vertical)
            KkuDoneIcon(large = true)
        }
    }
}
