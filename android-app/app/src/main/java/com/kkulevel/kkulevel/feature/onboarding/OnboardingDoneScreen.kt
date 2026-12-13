package com.kkulevel.kkulevel.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.image.AuthenticatedImages
import com.kkulevel.kkulevel.core.designsystem.image.KkuAuthenticatedPhoto

/** 02-9 온보딩 완료. 초대 코드를 보관한 사람은 첫 버튼이 [초대받은 약속 보기]예요. */
@Composable
fun OnboardingDoneScreen(
    viewModel: DoneViewModel,
    images: AuthenticatedImages,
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
                .padding(vertical = KkuSpacing.Xxl),
            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xl),
        ) {
            Column(Modifier.padding(horizontal = KkuSpacing.Screen), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                Text("내 꾸밈 기준이 완성됐어요", style = KkuText.ScreenTitle)
                Text(
                    "같은 착장도 사람마다 다르게 느껴져요. 이 차이를 반영해 내게 맞는 레벨을 추천해요.",
                    style = KkuText.Body, color = KkuColors.SecondaryText,
                )
                viewModel.summary?.let {
                    Spacer(Modifier.height(KkuSpacing.Sm))
                    ScaleSummaryCard(it)
                }
            }
            if (viewModel.ratedOutfits.isNotEmpty()) {
                Text("내가 평가한 착장", Modifier.padding(horizontal = KkuSpacing.Screen), style = KkuText.Section)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = KkuSpacing.Screen),
                    horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
                ) {
                    itemsIndexed(viewModel.ratedOutfits) { index, item ->
                        Column(verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
                            KkuAuthenticatedPhoto(
                                images, item.imageUrl, "기준 착장 ${index + 1}",
                                Modifier.width(138.dp).height(192.dp).clip(RoundedCornerShape(KkuRadius.Card)),
                                ContentScale.Fit,
                            )
                            Text("내 평가   Lv. ${item.score}", style = KkuText.CardTitle)
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.padding(start = KkuSpacing.Screen, end = KkuSpacing.Screen, bottom = KkuSpacing.Sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (viewModel.inviteCode != null) {
                KkuPrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = "초대받은 약속 보기",
                    onClick = { viewModel.takeInviteCode()?.let(onJoinInvite) },
                )
            } else {
                KkuPrimaryButton(modifier = Modifier.fillMaxWidth(), label = "첫 약속 만들기", onClick = onCreateAppointment)
            }
            TextButton(onClick = onHome) {
                Text("홈으로", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ScaleSummaryCard(summary: ScaleSummary) {
    Surface(color = KkuColors.SubtleSurface, shape = RoundedCornerShape(KkuRadius.Card)) {
        Column(Modifier.fillMaxWidth().padding(KkuSpacing.Lg), verticalArrangement = Arrangement.spacedBy(KkuSpacing.Sm)) {
            Text("전체 착장의 기준 점수와 비교하면", style = KkuText.BodySmall)
            Text("${summary.valueText} 평가했어요", style = KkuText.Heading)
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(KkuSpacing.Screen).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxWidth().height(KkuSpacing.Xs).background(KkuColors.Border, KkuRadius.Pill))
                Box(Modifier.width(2.dp).height(KkuSpacing.Lg).background(KkuColors.MutedText))
                Box(
                    Modifier.offset(x = (maxWidth - KkuSpacing.Lg) / 2 * summary.position)
                        .size(KkuSpacing.Lg).background(KkuColors.Primary, CircleShape),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (label in listOf("낮게", "기준", "높게")) {
                    Text(label, style = KkuText.Caption, color = KkuColors.MutedText)
                }
            }
            Text(summary.explanation, style = KkuText.BodySmall, color = KkuColors.SecondaryText)
        }
    }
}
