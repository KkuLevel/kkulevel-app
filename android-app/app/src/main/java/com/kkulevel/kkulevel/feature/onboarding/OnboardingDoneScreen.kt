package com.kkulevel.kkulevel.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.feature.auth.ui.StandInPrimaryButton

/** 02-9 온보딩 완료. 초대 코드를 보관한 사람은 첫 버튼이 [초대받은 약속 보기]예요. */
@Composable
fun OnboardingDoneScreen(
    viewModel: DoneViewModel,
    onJoinInvite: (code: String) -> Unit,
    onCreateAppointment: () -> Unit,
    onHome: () -> Unit,
) {
    // 평가 화면으로 되돌아가지 않게 시스템 뒤로 가기를 막아요
    BackHandler {}

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(40.dp))
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.height(24.dp))
            Text("내 꾸밈 기준이 완성됐어요", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("이제 약속마다 이 기준으로 레벨을 맞춰 드려요", color = MaterialTheme.colorScheme.onSurfaceVariant)
            viewModel.summary?.let {
                Spacer(Modifier.height(28.dp))
                ScaleSummaryCard(it)
            }
            Spacer(Modifier.height(32.dp))
        }
        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (viewModel.inviteCode != null) {
                StandInPrimaryButton(
                    text = "초대받은 약속 보기",
                    onClick = { viewModel.takeInviteCode()?.let(onJoinInvite) },
                )
            } else {
                StandInPrimaryButton(text = "첫 약속 만들기", onClick = onCreateAppointment)
            }
            TextButton(onClick = onHome) {
                Text("홈으로", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ScaleSummaryCard(summary: ScaleSummary) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Text("같은 착장을 다른 사람보다", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Text(summary.valueText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("주는 편이에요")
            Spacer(Modifier.height(12.dp))
            ScaleBar(summary)
            Spacer(Modifier.height(12.dp))
            Text(summary.explanation, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** 가운데가 평균, 칠한 점이 나. 왼쪽이 "덜 꾸민 걸로 봄". */
@Composable
private fun ScaleBar(summary: ScaleSummary) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clearAndSetSemantics { contentDescription = "${summary.valueText} 주는 편" },
    ) {
        val width = maxWidth
        val average = width / 2
        val me = average + (average - DotSize / 2) * summary.position

        Box(
            Modifier
                .offset(y = 24.dp)
                .fillMaxWidth()
                .height(6.dp)
                .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp)),
        )
        CenteredLabel("평균", average, width, top = 0.dp)
        Dot(average, filled = false)
        Dot(me, filled = true)
        // "나"는 점 바로 아래, 양 끝 문구는 그 아래 줄이라 차이가 커도 겹치지 않아요
        CenteredLabel("나", me, width, top = 40.dp)
        Text(
            "덜 꾸민 걸로 봄",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.offset(y = 58.dp),
        )
        Text(
            "더 꾸민 걸로 봄",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(y = 58.dp),
        )
    }
}

private val DotSize = 16.dp
private val LabelWidth = 40.dp

@Composable
private fun Dot(center: Dp, filled: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .offset(x = center - DotSize / 2, y = 19.dp)
            .size(DotSize)
            .background(if (filled) primary else MaterialTheme.colorScheme.surface, CircleShape)
            .border(2.dp, primary, CircleShape),
    )
}

/** [center] 아래 가운데 정렬. 막대 끝에서도 카드 밖으로 나가지 않아요. */
@Composable
private fun CenteredLabel(text: String, center: Dp, width: Dp, top: Dp) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .offset(x = (center - LabelWidth / 2).coerceIn(0.dp, width - LabelWidth), y = top)
            .width(LabelWidth),
    )
}
