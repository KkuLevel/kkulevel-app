package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuInfoPill
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.data.model.AppointmentParticipant

/** 사진 한 장을 그리는 자리. 화면이 인증 이미지 로더를 넣어 줘요 (테스트에서는 빈 상자). */
typealias LevelImage = @Composable (path: String, contentDescription: String, modifier: Modifier, onError: () -> Unit) -> Unit

/**
 * 레벨 사진 카드 (05 레벨 입력, 06 결과).
 *
 * [photoPath](그 레벨의 내 사진)가 있으면 그 사진을, 없으면 [outfitPath](내가 그 점수를 준 기준 착장)를
 * "기준 착장" 뱃지와 함께 보여 줘요. 둘 다 없으면 회색 자리에 [emptyTitle]·[emptySubtitle]을 보여 줘요.
 * 레벨이 있으면 왼쪽 위에 "Lv N" 뱃지를 붙여요.
 */
@Composable
internal fun LevelPhotoCard(
    level: Int,
    loading: Boolean,
    photoPath: String?,
    outfitPath: String?,
    emptyTitle: String,
    emptySubtitle: String,
    image: LevelImage,
    modifier: Modifier = Modifier,
    height: Dp,
) {
    var failed by remember(photoPath) { mutableStateOf(false) }
    val photo = photoPath.takeUnless { failed }
    val outfit = if (photo == null) outfitPath else null
    Box(
        modifier.fillMaxWidth().height(height)
            .clip(RoundedCornerShape(KkuRadius.Card))
            .background(KkuColors.MutedSurface),
    ) {
        val path = photo ?: outfit
        if (path != null) {
            val description = if (photo != null) "Lv $level 내 사진" else "Lv $level 기준 착장"
            image(path, description, Modifier.fillMaxWidth().height(height)) {
                if (photo != null && outfitPath != null) failed = true
            }
        } else if (loading) {
            KkuLoadingState(Modifier.matchParentSize())
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = KkuSpacing.Xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xs),
            ) {
                Text(emptyTitle, style = KkuText.Body, color = KkuColors.SecondaryText, textAlign = TextAlign.Center)
                Text(emptySubtitle, style = KkuText.Caption, color = KkuColors.MutedText, textAlign = TextAlign.Center)
            }
        }
        LevelBadge("Lv $level", Modifier.align(Alignment.TopStart).padding(KkuSpacing.Md))
        if (outfit != null) KkuInfoPill("기준 착장", Modifier.align(Alignment.TopEnd).padding(KkuSpacing.Md))
    }
}

@Composable
private fun LevelBadge(text: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        modifier.background(colors.primary, KkuRadius.Pill)
            .padding(horizontal = KkuSpacing.Smd, vertical = KkuSpacing.Xs),
        style = KkuText.Caption.copy(fontWeight = FontWeight.Bold),
        color = colors.onPrimary,
    )
}

/**
 * 참여자 입력 현황 카드 (05 레벨 입력, 05-B 대기).
 * 제출했는지만 보여 주고 점수는 보여 주지 않아요. 서버도 다른 사람의 레벨을 보내지 않아요 (A-8).
 *
 * @param meLabel 내가 아직 내지 않았을 때 내 이름 옆 문구. 다른 사람은 "대기"예요.
 * @param showBar 05-B처럼 낸 사람 수만큼 칸을 채운 막대를 보여 줄지
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ParticipantProgress(
    title: String,
    participants: List<AppointmentParticipant>,
    footnote: String,
    modifier: Modifier = Modifier,
    meLabel: String = "대기",
    showBar: Boolean = false,
) {
    val names = participantNames(participants)
    val done = participants.count { it.submitted }
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KkuRadius.Card),
        color = KkuColors.SubtleSurface,
        border = BorderStroke(1.dp, KkuColors.Border),
    ) {
        Column(Modifier.padding(KkuSpacing.Xl), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    Modifier.weight(1f),
                    style = KkuText.Label.copy(fontWeight = FontWeight.Bold),
                    color = KkuColors.Text,
                )
                Text("$done/${participants.size} 완료", style = KkuText.Label, color = KkuColors.SecondaryText)
            }
            if (showBar) {
                Row(horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
                    repeat(participants.size) { index ->
                        Box(
                            Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (index < done) MaterialTheme.colorScheme.primary else KkuColors.Divider),
                        )
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
            ) {
                participants.forEachIndexed { index, participant ->
                    val pending = if (participant.isMe) meLabel else "대기"
                    PersonChip(names[index], participant.submitted, pending)
                }
            }
            Text(footnote, style = KkuText.Caption, color = KkuColors.MutedText)
        }
    }
}

@Composable
private fun PersonChip(name: String, submitted: Boolean, pendingLabel: String) {
    val label = "$name ${if (submitted) "완료" else pendingLabel}"
    Row(
        Modifier.clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckAvatar(submitted)
        Text(label, style = KkuText.Label, color = if (submitted) KkuColors.Text else KkuColors.Hint)
    }
}

/** 동그란 아바타. 제출했으면 앱 색 바탕에 체크 표시예요. */
@Composable
private fun CheckAvatar(checked: Boolean, size: Dp = 22.dp) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).background(if (checked) colors.primary else KkuColors.Divider, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                painterResource(R.drawable.symbol_check_24),
                contentDescription = null,
                modifier = Modifier.size(size * 0.6f),
                tint = colors.onPrimary,
            )
        }
    }
}
