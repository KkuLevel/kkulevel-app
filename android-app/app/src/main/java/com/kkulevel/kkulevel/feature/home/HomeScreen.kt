package com.kkulevel.kkulevel.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentCard
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentStatus
import com.kkulevel.kkulevel.core.designsystem.KkuBottomSheet
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuPrimaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSecondaryButton
import com.kkulevel.kkulevel.core.designsystem.KkuSectionHeading
import com.kkulevel.kkulevel.core.designsystem.KkuSheetAction
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuTabHeader
import com.kkulevel.kkulevel.core.designsystem.KkuTabHeaderIconAction
import com.kkulevel.kkulevel.core.designsystem.KkuText
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute

/** 내비게이션이 부르는 03 홈 진입점이에요. 홈이 다시 보일 때마다(다른 화면에서 돌아오거나 탭을 바꿀 때) 다시 불러요. */
@Composable
internal fun HomeRoute(
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.load() }
    HomeScreen(
        state = state,
        onOpen = navigator::open,
        onRetry = viewModel::load,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

/**
 * 03 홈 (Figma 107:353). 상태만 받아 그려요.
 *
 * 헤더의 종 아이콘은 11 알림 목록을 열어요. [+]는 Flutter처럼 약속 만들기(04)와
 * 초대 코드로 입장(04-B)을 고르는 시트를 띄워요.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    state: HomeUiState,
    onOpen: (KkuRoute) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var choosingStart by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        KkuTabHeader("꾸레벨") {
            KkuTabHeaderIconAction(R.drawable.symbol_notifications_24, "알림", { onOpen(KkuRoute.Notifications) })
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val appointments = state.appointments) {
                HomeAppointments.Loading -> KkuLoadingState()
                is HomeAppointments.Error ->
                    KkuErrorState(appointments.message, onRetry, Modifier.align(Alignment.Center))
                is HomeAppointments.Loaded -> {
                    PullToRefreshBox(state.refreshing, onRefresh, Modifier.fillMaxSize()) {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = if (appointments.isEmpty) {
                                PaddingValues(0.dp)
                            } else {
                                PaddingValues(
                                    start = KkuSpacing.Screen,
                                    top = KkuSpacing.Lg,
                                    end = KkuSpacing.Screen,
                                    // [+]에 마지막 카드가 가리지 않게
                                    bottom = 96.dp,
                                )
                            },
                            verticalArrangement = Arrangement.spacedBy(KkuSpacing.Md),
                        ) {
                            if (appointments.isEmpty) {
                                item { Box(Modifier.fillParentMaxSize()) { HomeEmpty(state.banner, onOpen) } }
                            } else {
                                val sections = listOf("다가오는 약속" to appointments.upcoming, "지난 약속" to appointments.past)
                                    .filter { it.second.isNotEmpty() }
                                sections.forEachIndexed { index, (title, cards) ->
                                    section(title, cards, state.banner.takeIf { index == 0 }, first = index == 0, state.feedbackLevels, onOpen)
                                }
                            }
                        }
                    }
                    if (!appointments.isEmpty) {
                        FloatingActionButton(
                            onClick = { choosingStart = true },
                            modifier = Modifier.align(Alignment.BottomEnd)
                                .padding(end = KkuSpacing.Screen, bottom = KkuSpacing.Xl)
                                .size(KkuSize.Fab),
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(KkuSize.FabElevation),
                        ) {
                            Icon(painterResource(R.drawable.symbol_add_24), contentDescription = "약속 추가")
                        }
                    }
                }
            }
        }
    }
    if (choosingStart) {
        KkuBottomSheet(onDismiss = { choosingStart = false }) {
            KkuSheetAction("약속 만들기", {
                choosingStart = false
                onOpen(KkuRoute.AppointmentCreate)
            })
            KkuSheetAction("초대 코드로 입장", {
                choosingStart = false
                onOpen(KkuRoute.AppointmentJoin())
            })
            Spacer(Modifier.height(KkuSpacing.Lg))
        }
    }
}

/**
 * 영역 제목과 카드들. 배너는 첫 영역 제목과 한 항목으로 그려요. 배너가 목록보다 늦게 오면 따로 둔 항목은
 * 맨 위에 끼어들고, LazyColumn은 보고 있던 제목을 그 자리에 두므로 배너가 화면 위로 밀려나 보이지 않아요.
 */
private fun LazyListScope.section(
    title: String,
    cards: List<HomeCard>,
    banner: HomeBanner?,
    first: Boolean,
    feedbackLevels: Map<Long, Int?>,
    onOpen: (KkuRoute) -> Unit,
) {
    item(key = title) {
        Column {
            banner?.let { FeedbackBanner(it, onOpen, Modifier.padding(bottom = KkuSpacing.Screen)) }
            // 앞 영역의 마지막 카드와 한 칸 더 띄워요
            KkuSectionHeading(title, Modifier.padding(top = if (first) 0.dp else KkuSpacing.Md), detail = "${cards.size}")
        }
    }
    items(cards, key = { it.id }) { card ->
        KkuAppointmentCard(
            title = card.title,
            schedule = card.schedule,
            participantCount = card.participantCount,
            status = card.status,
            onClick = { onOpen(card.destination) },
            submittedCount = card.submittedCount,
            recommendation = feedbackLevels[card.id],
            onFeedback = if (card.id in feedbackLevels) ({ onOpen(KkuRoute.Feedback(card.id)) }) else null,
        )
    }
}

@Composable
private fun FeedbackBanner(banner: HomeBanner, onOpen: (KkuRoute) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = { onOpen(KkuRoute.Feedback(banner.appointmentId)) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(KkuRadius.Field),
        color = KkuColors.MutedSurface,
    ) {
        Row(
            Modifier.padding(horizontal = KkuSpacing.Lg, vertical = KkuSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(KkuSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                banner.text,
                Modifier.weight(1f),
                style = KkuText.BodySmall,
                color = KkuColors.SecondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                painterResource(R.drawable.symbol_chevron_right_24),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = KkuColors.Hint,
            )
        }
    }
}

@Composable
private fun HomeEmpty(banner: HomeBanner?, onOpen: (KkuRoute) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = KkuSpacing.Screen)) {
        banner?.let { FeedbackBanner(it, onOpen, Modifier.padding(top = KkuSpacing.Lg)) }
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("아직 약속이 없어요", style = KkuText.Section)
            Spacer(Modifier.height(KkuSpacing.Md))
            Text(
                "함께 입을 옷이 고민되나요? 약속을 만들거나 초대 코드로 참여해 내게 맞는 레벨을 받아 보세요.",
                style = KkuText.Body,
                color = KkuColors.MutedText,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(KkuSpacing.Xxl))
            KkuPrimaryButton("첫 약속 만들기", { onOpen(KkuRoute.AppointmentCreate) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(KkuSpacing.Md))
            KkuSecondaryButton("초대 코드로 입장", { onOpen(KkuRoute.AppointmentJoin()) }, Modifier.fillMaxWidth())
        }
    }
}

private val PreviewCards = listOf(
    HomeCard(
        1, "토요일 성수 브런치", "11.7 (토) 오후 1:00 · 성수", 3,
        KkuAppointmentStatus.Resulted, 3, KkuRoute.Result(1),
    ),
    HomeCard(
        2, "동아리 회식", "11.12 (목) 오후 7:00 · 흑석", 5,
        KkuAppointmentStatus.MyInputNeeded, 2, KkuRoute.LevelInput(2),
    ),
    HomeCard(
        3, "지훈이랑 영화", "11.15 (일) 오후 3:00 · 용산", 2,
        KkuAppointmentStatus.WaitingForOthers, 1, KkuRoute.LevelWaiting(3),
    ),
)

@Preview(showBackground = true, widthDp = 393, heightDp = 760)
@Composable
private fun HomeScreenPreview() {
    KkuTheme {
        HomeScreen(
            HomeUiState(
                HomeAppointments.Loaded(PreviewCards, emptyList()),
                HomeBanner(9, "어제 '을지로 저녁' 어땠어요? 피드백 남기기"),
            ),
            {}, {}, {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 760)
@Composable
private fun HomeEmptyPreview() {
    KkuTheme {
        HomeScreen(HomeUiState(HomeAppointments.Loaded(emptyList(), emptyList())), {}, {}, {})
    }
}
