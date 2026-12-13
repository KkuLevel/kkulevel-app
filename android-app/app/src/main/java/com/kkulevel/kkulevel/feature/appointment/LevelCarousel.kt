package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuLevelSlider
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.levelLabel
import kotlin.math.abs
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@Composable
internal fun LevelCarousel(state: LevelInputUiState, image: LevelImage, onLevelChange: (Int) -> Unit) {
    // 가운데 착장은 미리보기예요. 스와이프하거나 직접 고르기 전에는 제출할 수 없어요.
    val target = (state.level ?: 3) - 1
    val pager = rememberPagerState(initialPage = target) { 5 }
    val haptic = LocalHapticFeedback.current
    val select by rememberUpdatedState<(Int) -> Unit> { level ->
        if (state.editable && level != state.level) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onLevelChange(level)
        }
    }

    // 새 선택이 들어오면 이전 이동과 관찰을 함께 취소해요. 이동 중에는 중간 페이지를 내보내지 않아요.
    LaunchedEffect(state.level, state.editable) {
        if (pager.currentPage != target || pager.currentPageOffsetFraction != 0f) {
            // 직접 스와이프가 애니메이션을 취소해도 아래 관찰은 계속해요.
            launch { pager.animateScrollToPage(target, animationSpec = tween(220)) }.join()
        }
        if (state.editable) {
            snapshotFlow { if (pager.isScrollInProgress) null else pager.currentPage }
                .filterNotNull().collect { if (it != target) select(it + 1) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardHeight = (maxWidth * 0.95f).coerceIn(250.dp, 420.dp)
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = maxOf(maxWidth * 0.15f, (maxWidth - 340.dp) / 2)),
            pageSpacing = KkuSpacing.Smd,
            userScrollEnabled = state.editable,
            modifier = Modifier.testTag("levelPager"),
        ) { page ->
            val level = page + 1
            val photo = state.photoPaths[level]
            val checked = level in state.photoPaths
            LevelPhotoCard(
                level = level,
                photoPath = photo,
                outfitPath = if (checked) state.outfitPaths?.get(level) else null,
                emptyTitle = "Lv. $level",
                emptySubtitle = levelLabel(level),
                image = image,
                height = cardHeight,
                showLabel = page == pager.currentPage,
                loading = !checked || (photo == null && state.outfitPaths == null),
                modifier = Modifier.graphicsLayer {
                    val distance = abs(pager.getOffsetDistanceInPages(page)).coerceAtMost(1f)
                    scaleY = 1f - 0.12f * distance
                    alpha = 1f - 0.48f * distance
                }.clickable(enabled = state.editable, onClickLabel = "레벨 $level 선택") { select(level) },
            )
        }
    }
    Spacer(Modifier.height(KkuSpacing.Md))
    Text(
        state.level?.let { "Lv. $it  ·  ${levelLabel(it)}" } ?: "레벨을 골라 주세요",
        Modifier.fillMaxWidth(), style = KkuText.Section, textAlign = TextAlign.Center,
    )
    KkuLevelSlider(state.level, select, Modifier.fillMaxWidth().testTag("levelSlider"), enabled = state.editable)
    Row(Modifier.fillMaxWidth()) {
        Text(levelLabel(1), Modifier.weight(1f), style = KkuText.Caption, color = KkuColors.MutedText)
        Text(levelLabel(5), Modifier.weight(1f), style = KkuText.Caption, color = KkuColors.MutedText, textAlign = TextAlign.End)
    }
}
