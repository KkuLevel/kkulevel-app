package com.kkulevel.kkulevel.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.feature.auth.ui.StandInPrimaryButton

/** 02-0 온보딩 안내. 02에서 쓸 착장 목록을 여기서 미리 불러와요. */
@Composable
fun OnboardingIntroScreen(
    viewModel: IntroViewModel,
    onStart: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val count = (state as? IntroUiState.Ready)?.outfitCount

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
            Spacer(Modifier.height(32.dp))
            // TODO(design): 온보딩 일러스트가 나오면 바꿔요
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("온보딩 일러스트", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(28.dp))
            Text("먼저 내 꾸밈 기준을 알려 주세요", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            val outfits = if (count == null) "착장을" else "착장 ${count}개를"
            Text(
                "$outfits 보고, 내가 이렇게 입고 나간다면 몇 점일지 1~5로 골라 주세요.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Point(1, "남 기준 말고 내 기준으로", "같은 착장도 사람마다 점수가 달라요. 그 차이가 핵심이에요")
                Point(2, "정답은 없어요", "오래 고민하지 말고 감으로 골라 주세요")
                Point(3, "약 1분이면 끝나요", "마이페이지에서 언제든 다시 할 수 있어요")
            }
            if (state is IntroUiState.Failed) {
                Spacer(Modifier.height(20.dp))
                Text("착장을 불러오지 못했어요", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = viewModel::retry) { Text("다시 시도") }
            }
            Spacer(Modifier.height(32.dp))
        }
        StandInPrimaryButton(
            text = "시작하기",
            onClick = onStart,
            enabled = state !is IntroUiState.Failed,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }
}

@Composable
private fun Point(number: Int, title: String, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
        }
        Column {
            Text(title, fontWeight = FontWeight.Bold)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
