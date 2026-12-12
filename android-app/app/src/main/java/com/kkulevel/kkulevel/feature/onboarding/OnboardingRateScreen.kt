package com.kkulevel.kkulevel.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkulevel.kkulevel.feature.auth.ui.StandInBackBar
import com.kkulevel.kkulevel.feature.auth.ui.StandInPrimaryButton
import com.kkulevel.kkulevel.feature.auth.ui.StandInSecondaryButton

/**
 * 02 기준 착장 평가.
 *
 * [fromMypage]면 08-A에서 다시 매기러 온 거라, 제출 뒤 02-9 대신 [onRatedAgain]으로 돌아가요.
 * [outfitImage]에는 #193의 착장 이미지 요소를 넘겨요. 넘기지 않으면 자리 표시만 보여요.
 */
@Composable
fun OnboardingRateScreen(
    viewModel: RateViewModel,
    snackbar: SnackbarHostState,
    fromMypage: Boolean,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onRatedAgain: (message: String) -> Unit,
    outfitImage: @Composable (imageUrl: String, description: String) -> Unit = { _, description ->
        OutfitPlaceholder(description)
    },
) {
    val state by viewModel.state.collectAsState()
    val scroll = rememberScrollState()

    // 첫 착장에서는 시스템 뒤로 가기가 화면을 닫아요
    BackHandler(enabled = state.index > 0 || state.submitting) { viewModel.back() }
    LaunchedEffect(state.index) { scroll.scrollTo(0) }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.onMessageShown()
        }
    }
    LaunchedEffect(state.submitted) {
        if (state.submitted) {
            viewModel.onNavigated()
            if (fromMypage) onRatedAgain("내 꾸밈 기준을 다시 매겼어요") else onDone()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        StandInBackBar(
            title = "",
            onBack = { if (!viewModel.back()) onClose() },
            trailing = if (state.outfits.isEmpty()) null else "${state.index + 1} / ${state.outfits.size}",
            enabled = !state.submitting,
        )
        val outfit = state.outfit
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            state.loadFailed || outfit == null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("착장을 불러오지 못했어요", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                StandInSecondaryButton(text = "다시 시도", onClick = viewModel::retry)
            }

            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scroll)
                        .padding(horizontal = 24.dp),
                ) {
                    ProgressSegments(total = state.outfits.size, filled = state.index + 1)
                    Spacer(Modifier.height(20.dp))
                    Text("이 착장은 내 기준 몇 점?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "내가 이렇게 입고 나간다면 얼마나 꾸민 건지 골라 주세요",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(18.dp))
                    outfitImage(outfit.imageUrl, "기준 착장 ${state.index + 1}")
                    if (outfit.tags.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            outfit.tags.forEach { TagChip(it) }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    ScoreDisplay(state.score, state.score?.let { state.levelLabels[it] })
                    Spacer(Modifier.height(14.dp))
                    // 임시 요소. #192의 WF/Slider(값 없는 상태에서 시작)로 바꿔요
                    ScorePicker(state.score, enabled = !state.submitting, onSelect = viewModel::select)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(state.levelLabels[1].orEmpty(), style = MaterialTheme.typography.labelSmall)
                        Text(state.levelLabels[5].orEmpty(), style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(32.dp))
                }
                StandInPrimaryButton(
                    text = if (state.isLast) "완료" else "다음",
                    onClick = viewModel::next,
                    enabled = state.canProceed,
                    loading = state.submitting,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun ProgressSegments(total: Int, filled: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "${total}개 중 ${filled}번째" },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        repeat(total) { i ->
            val color = if (i < filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
            Box(
                Modifier
                    .weight(1f)
                    .height(3.dp)
                    .background(color, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun OutfitPlaceholder(description: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.15f)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text("착장 이미지", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TagChip(tag: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(percent = 50)) {
        Text(
            "#$tag",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** 큰 점수 "3 / 5"와 구간 문구. 고르기 전에는 "-". */
@Composable
private fun ScoreDisplay(score: Int?, label: String?) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(score?.toString() ?: "-", fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text(" / 5", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            if (score == null) "아래에서 골라 주세요" else label.orEmpty(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScorePicker(selected: Int?, enabled: Boolean, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..5).forEach { score ->
            val chosen = score == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = chosen, enabled = enabled, role = Role.RadioButton) { onSelect(score) },
                shape = RoundedCornerShape(8.dp),
                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    "$score",
                    textAlign = TextAlign.Center,
                    color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
        }
    }
}
