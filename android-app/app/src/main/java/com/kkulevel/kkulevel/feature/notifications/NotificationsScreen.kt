package com.kkulevel.kkulevel.feature.notifications

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.notifications.data.NotificationItem
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZonedDateTime

/**
 * 내비게이션이 부르는 진입점이에요. 알림을 누르면 [onOpen]으로 갈 화면을 알려줘요.
 * 화면이 다시 보일 때마다 목록을 새로 불러와서, 그 사이 받은 푸시가 목록에 들어와요.
 * 화면이 떠 있는 동안 들어오는 알림을 바로 끼워 넣는 건 #197(푸시)에서 해요.
 */
@Composable
fun NotificationsRoute(
    onBack: () -> Unit,
    onOpen: (NotificationTarget) -> Unit,
    modifier: Modifier = Modifier,
    clock: Clock = remember { Clock.systemDefaultZone() },
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnOpen by rememberUpdatedState(onOpen)
    val snackbarHostState = remember { SnackbarHostState() }
    val markAllFailedMessage = stringResource(R.string.notifications_mark_all_failed)
    var now by remember { mutableStateOf(ZonedDateTime.now(clock)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        now = ZonedDateTime.now(clock) // 상대 시간도 다시 계산해요
        viewModel.load()
    }
    LaunchedEffect(viewModel) {
        viewModel.openEvents.collect { currentOnOpen(it) }
    }
    LaunchedEffect(viewModel) {
        viewModel.markAllReadFailed.collect { snackbarHostState.showSnackbar(markAllFailedMessage) }
    }
    NotificationsScreen(
        uiState = uiState,
        now = now,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onItemClick = viewModel::onItemClick,
        onMarkAllRead = viewModel::onMarkAllRead,
        onRetry = viewModel::load,
        modifier = modifier,
    )
}

@Composable
fun NotificationsScreen(
    uiState: NotificationsUiState,
    now: ZonedDateTime,
    onBack: () -> Unit,
    onItemClick: (NotificationItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    // Material 기본 글자 스타일(줄 높이 24sp)을 빼고 서체의 기본 줄 높이를 써요. 와이어프레임의 줄 높이가 "normal"이에요
    CompositionLocalProvider(LocalTextStyle provides TextStyle.Default) {
        NotificationsScaffold(uiState, now, onBack, onItemClick, onMarkAllRead, onRetry, modifier, snackbarHostState)
    }
}

@Composable
private fun NotificationsScaffold(
    uiState: NotificationsUiState,
    now: ZonedDateTime,
    onBack: () -> Unit,
    onItemClick: (NotificationItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
    snackbarHostState: SnackbarHostState,
) {
    Scaffold(
        modifier = modifier,
        containerColor = Style.Background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) {
                Snackbar(it, containerColor = Style.Text, contentColor = Style.Background)
            }
        },
        topBar = { NotificationsNavBar(hasUnread = uiState.hasUnread, onBack = onBack, onMarkAllRead = onMarkAllRead) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                uiState.items.isEmpty() && uiState.isLoading ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Style.Text)

                uiState.items.isEmpty() && uiState.hasError ->
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.notifications_error), fontSize = Style.BodyTextSize, color = Style.Text)
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.notifications_retry), color = Style.Text)
                        }
                    }

                uiState.items.isEmpty() ->
                    Text(
                        text = stringResource(R.string.notifications_empty),
                        fontSize = Style.BodyTextSize,
                        color = Style.TextGray,
                        modifier = Modifier.align(Alignment.Center),
                    )

                else ->
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = Style.ListTopGap)) {
                        itemsIndexed(uiState.items, key = { _, item -> item.id }) { index, item ->
                            NotificationRow(item = item, now = now, onClick = { onItemClick(item) })
                            // 마지막 행 아래에는 구분선이 없어요
                            if (index < uiState.items.lastIndex) {
                                HorizontalDivider(Modifier.padding(horizontal = Style.BodyPadding), thickness = 1.dp, color = Style.Divider)
                            }
                        }
                    }
            }
        }
    }
}

/** 52dp 상단 바. #194의 공통 상단 바가 오면 바꿔요 */
@Composable
private fun NotificationsNavBar(
    hasUnread: Boolean,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
) {
    val backLabel = stringResource(R.string.notifications_back)
    val title = stringResource(R.string.notifications_title)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Style.Background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(Style.NavBarHeight)
                .padding(horizontal = Style.NavBarPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 화살표와 제목을 한 덩어리로 눌러요. 글자 위치는 와이어프레임대로 두고 누르는 높이는 48dp를 지켜요
        Row(
            modifier =
                Modifier
                    .height(Style.NavTouchSize)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics(mergeDescendants = true) { contentDescription = "$backLabel, $title" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackArrow()
            Spacer(Modifier.width(Style.NavBarGap))
            Text(text = title, fontSize = Style.TitleSize, fontWeight = FontWeight.Bold, color = Style.Text)
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier =
                Modifier
                    .height(Style.NavTouchSize)
                    .clickable(enabled = hasUnread, role = Role.Button, onClick = onMarkAllRead),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.notifications_mark_all_read),
                fontSize = Style.MarkAllReadSize,
                fontWeight = FontWeight.Medium,
                // 읽을 게 없으면 흐리게
                color = if (hasUnread) Style.MarkAllRead else Style.TextGray,
            )
        }
    }
}

/** 와이어프레임의 "←"(Noto Sans KR 22sp)와 같은 크기로 그려요. 기기 기본 서체의 화살표는 더 작아요 */
@Composable
private fun BackArrow() {
    Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
        val stroke = 1.6.dp.toPx()
        val midY = size.height / 2
        val head = 6.dp.toPx()
        drawLine(Style.Text, Offset(0f, midY), Offset(size.width, midY), stroke, StrokeCap.Round)
        drawLine(Style.Text, Offset(0f, midY), Offset(head, midY - head), stroke, StrokeCap.Round)
        drawLine(Style.Text, Offset(0f, midY), Offset(head, midY + head), stroke, StrokeCap.Round)
    }
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    now: ZonedDateTime,
    onClick: () -> Unit,
) {
    val unreadLabel = stringResource(R.string.notifications_unread)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                // 갈 곳을 모르는 알림은 눌러도 반응이 없으니 버튼으로 읽히지 않게 해요
                .clickable(enabled = item.target != null, role = Role.Button, onClick = onClick)
                .semantics { if (item.isUnread) stateDescription = unreadLabel }
                .padding(horizontal = Style.BodyPadding, vertical = Style.RowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(Style.RowGap),
    ) {
        // 점 칸은 읽은 행도 같은 크기로 차지해서 글이 같은 줄에 맞아요
        Box(Modifier.size(Style.DotColumnWidth, Style.DotColumnHeight)) {
            if (item.isUnread) {
                Box(Modifier.padding(top = Style.DotTop).size(Style.DotSize).background(Style.Accent, CircleShape))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Style.TextGap)) {
            Text(
                text = item.body.ifBlank { item.title },
                fontSize = Style.BodyTextSize,
                fontWeight = if (item.isUnread) FontWeight.Medium else FontWeight.Normal,
                color = if (item.isUnread) Style.Text else Style.TextRead,
            )
            Text(
                text = relativeTimeText(relativeTime(item.createdAt, now)),
                fontSize = Style.TimeSize,
                fontWeight = FontWeight.Normal,
                color = Style.TextGray,
            )
        }
    }
}

@Composable
private fun relativeTimeText(time: RelativeTime): String =
    when (time) {
        RelativeTime.JustNow -> stringResource(R.string.notifications_time_just_now)
        is RelativeTime.MinutesAgo -> stringResource(R.string.notifications_time_minutes, time.minutes)
        is RelativeTime.HoursAgo -> stringResource(R.string.notifications_time_hours, time.hours)
        RelativeTime.Yesterday -> stringResource(R.string.notifications_time_yesterday)
        is RelativeTime.DaysAgo -> stringResource(R.string.notifications_time_days, time.days)
        is RelativeTime.OnDate -> stringResource(R.string.notifications_time_date, time.date.monthValue, time.date.dayOfMonth)
    }

private typealias Style = NotificationsWireframeStyle

@Preview(showBackground = true)
@Composable
private fun NotificationsScreenPreview() {
    val now = OffsetDateTime.now()
    MaterialTheme {
        NotificationsScreen(
            uiState =
                NotificationsUiState(
                    isLoading = false,
                    items =
                        listOf(
                            NotificationItem(1, "submitted", 7, "레벨 입력 1/3", "민지님이 '토요일 성수 브런치'에 초대했어요", now.minusMinutes(5)),
                            NotificationItem(2, "result", 2, "결과가 나왔어요", "결과가 나왔어요: 오늘은 너 기준 4", now.minusHours(3), now),
                        ),
                ),
            now = ZonedDateTime.now(),
            onBack = {},
            onItemClick = {},
            onMarkAllRead = {},
            onRetry = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NotificationsEmptyPreview() {
    MaterialTheme {
        NotificationsScreen(
            uiState = NotificationsUiState(isLoading = false),
            now = ZonedDateTime.now(),
            onBack = {},
            onItemClick = {},
            onMarkAllRead = {},
            onRetry = {},
        )
    }
}
