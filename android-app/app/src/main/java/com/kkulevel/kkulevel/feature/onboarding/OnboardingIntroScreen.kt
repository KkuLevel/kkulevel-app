package com.kkulevel.kkulevel.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto

/** 02-0 온보딩 안내. 02에서 쓸 착장 목록을 여기서 미리 불러와요. */
@Composable
fun OnboardingIntroScreen(
    viewModel: IntroViewModel,
    images: AuthenticatedImages,
    onStart: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = KkuSpacing.Screen),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (val ready = state) {
            IntroUiState.Loading -> KkuLoadingState()
            IntroUiState.Failed -> KkuErrorState("착장을 불러오지 못했어요", viewModel::retry)
            is IntroUiState.Ready -> {
                Column(
                    Modifier.weight(1f).widthIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(Modifier.height(KkuSpacing.Xxl))
                    Text("같은 옷도 사람마다\n다르게 느껴져요", style = KkuText.Score)
                    Spacer(Modifier.height(KkuSpacing.Md))
                    Text(
                        "사진을 보고 내 기준으로 꾸밈 정도를 골라 주세요. 약속마다 친구들과 얼마나 맞춰 입으면 좋을지 내 기준으로 알려 드려요.",
                        style = KkuText.Body, color = KkuColors.SecondaryText,
                    )
                    Spacer(Modifier.height(KkuSpacing.Xxl))
                    Row(
                        Modifier.fillMaxWidth().aspectRatio(1.15f),
                        horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
                    ) {
                        ready.previews.forEachIndexed { index, path ->
                            KkuAuthenticatedPhoto(
                                images, path, "기준 착장 ${index + 1}",
                                Modifier.weight(1f).fillMaxHeight(if (index == 1) 1f else 0.82f)
                                    .align(Alignment.CenterVertically).clip(RoundedCornerShape(KkuRadius.Card)),
                            )
                        }
                    }
                    Spacer(Modifier.height(KkuSpacing.Xl))
                    Text("착장 ${ready.outfitCount}장  ·  약 1분", style = KkuText.CardTitle)
                    Text("마이페이지에서 언제든 다시 평가할 수 있어요", style = KkuText.BodySmall, color = KkuColors.MutedText)
                    Spacer(Modifier.height(KkuSpacing.Xxl))
                }
                KkuPrimaryButton("시작하기", onStart, Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(vertical = KkuSpacing.Lg))
            }
        }
    }
}
