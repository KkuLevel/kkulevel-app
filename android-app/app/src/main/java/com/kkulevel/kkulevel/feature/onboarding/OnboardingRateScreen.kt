package com.kkulevel.kkulevel.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto
import com.kkulevel.kkulevel.core.designsystem.levelLabel
import kotlinx.coroutines.delay

/**
 * 02 기준 착장 평가.
 *
 * [fromMypage]면 08-A에서 다시 매기러 온 거라, 제출 뒤 02-9 대신 [onRatedAgain]으로 돌아가요.
 */
@Composable
fun OnboardingRateScreen(
    viewModel: RateViewModel,
    snackbar: SnackbarHostState,
    fromMypage: Boolean,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onRatedAgain: (message: String) -> Unit,
    images: AuthenticatedImages,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var advancing by remember(state.index) { mutableStateOf(false) }
    LaunchedEffect(advancing) {
        if (advancing) {
            delay(350)
            viewModel.next()
        }
    }

    // 첫 착장에서는 시스템 뒤로 가기가 화면을 닫아요
    BackHandler(enabled = state.index > 0 || state.submitting) { viewModel.back() }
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
        val outfit = state.outfit
        KkuScreenHeader(
            title = if (outfit == null) "착장 평가" else "착장 평가   ${state.index + 1} / ${state.outfits.size}",
            onNavigate = if (state.submitting) null else ({ if (!viewModel.back()) onClose() }),
            progress = outfit?.let { state.index + 1 to state.outfits.size },
        )
        when {
            state.loading -> KkuLoadingState()
            state.loadFailed || outfit == null -> KkuErrorState("착장을 불러오지 못했어요", viewModel::retry)
            else -> BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val imageHeight = (maxHeight - if (state.isLast) 304.dp else 240.dp).coerceIn(250.dp, 620.dp)
                val scroll = rememberScrollState()
                LaunchedEffect(state.index) { scroll.scrollTo(0) }
                Column(
                    Modifier.widthIn(max = 560.dp).verticalScroll(scroll).padding(KkuSpacing.Screen),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
                ) {
                    Text("내가 이렇게 입으면 몇 레벨일까요?", style = KkuText.Heading)
                    Crossfade(
                        targetState = outfit, animationSpec = tween(180), label = "기준 착장",
                        modifier = Modifier.fillMaxWidth().height(imageHeight).clip(RoundedCornerShape(KkuRadius.Card)),
                    ) { item ->
                        KkuAuthenticatedPhoto(images, item.imageUrl, "기준 착장 ${item.displayOrder}", Modifier.fillMaxSize(), ContentScale.Fit)
                    }
                    if (outfit.tags.isNotEmpty()) {
                        Text(outfit.tags.joinToString("  ·  "), style = KkuText.BodySmall, color = KkuColors.SecondaryText)
                    }
                    Text(
                        state.score?.let { "Lv. $it  ·  ${levelLabel(it)}" } ?: "레벨을 골라 주세요",
                        style = KkuText.CardTitle,
                    )
                    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Xs)) {
                        for (level in 1..5) {
                            val chosen = level == state.score
                            Surface(
                                modifier = Modifier.weight(1f).heightIn(min = KkuSize.TouchTarget)
                                    .semantics { contentDescription = levelLabel(level) }
                                    .selectable(chosen, enabled = !state.submitting, role = Role.RadioButton) {
                                        viewModel.select(level)
                                        advancing = !state.isLast
                                    },
                                color = if (chosen) KkuColors.Primary else KkuColors.MutedSurface,
                                shape = if (chosen) KkuRadius.Pill else RoundedCornerShape(KkuRadius.Field),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$level", style = KkuText.Section, color = if (chosen) KkuColors.OnPrimary else KkuColors.Text)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(levelLabel(1), Modifier.weight(1f), style = KkuText.Caption)
                        Text(levelLabel(5), Modifier.weight(1f), style = KkuText.Caption, textAlign = TextAlign.End)
                    }
                    if (state.isLast) {
                        KkuPrimaryButton("평가 완료", viewModel::next, Modifier.fillMaxWidth(), state.canProceed, state.submitting)
                    }
                }
            }
        }
    }
}
