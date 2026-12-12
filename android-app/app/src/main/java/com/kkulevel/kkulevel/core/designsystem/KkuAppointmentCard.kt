package com.kkulevel.kkulevel.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme

enum class KkuAppointmentStatus(val label: String) {
    Resulted("결과 나옴"),
    MyInputNeeded("내 입력 필요"),
    WaitingForOthers("상대 입력 대기"),
}

@Composable
fun KkuStatusBadge(status: KkuAppointmentStatus, modifier: Modifier = Modifier) {
    val highlighted = status == KkuAppointmentStatus.Resulted
    val colors = MaterialTheme.colorScheme
    Text(
        text = status.label,
        modifier = modifier.background(if (highlighted) colors.primary else KkuColors.MutedSurface, RoundedCornerShape(KkuRadius.Badge))
            .padding(horizontal = KkuSpacing.Smd, vertical = KkuSpacing.Xs),
        color = if (highlighted) colors.onPrimary else KkuColors.SecondaryText,
        style = KkuText.Caption,
    )
}

@Composable
fun KkuAppointmentCard(
    title: String,
    schedule: String,
    participantCount: Int,
    status: KkuAppointmentStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    footer: String? = null,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KkuRadius.Card),
        border = BorderStroke(1.dp, KkuColors.Border),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(KkuSpacing.Lg), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = KkuText.CardTitle, modifier = Modifier.weight(1f))
                KkuStatusBadge(status)
            }
            Text(schedule, style = KkuText.BodySmall, color = KkuColors.MutedText)
            Text("참여자 ${participantCount}명", style = KkuText.BodySmall, color = KkuColors.SecondaryText)
            footer?.let { Text(it, style = KkuText.Label) }
        }
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun KkuAppointmentCardPreview() {
    KkuTheme {
        Column(Modifier.padding(KkuSpacing.Screen), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md)) {
            for (status in KkuAppointmentStatus.entries) {
                KkuAppointmentCard("토요일 성수 브런치", "11.7 (토) 오후 1:00 · 성수", 3, status, {})
            }
        }
    }
}
