package com.kkulevel.kkulevel.feature.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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

@OptIn(ExperimentalMaterial3Api::class)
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
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.notifications_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        // 아이콘 의존성(material-icons)이 없어 글자 화살표를 써요. 디자인 시스템(#194)이 오면 아이콘으로 바꿔요
                        val backLabel = stringResource(R.string.notifications_back)
                        Text("←", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = backLabel })
                    }
                },
                actions = {
                    TextButton(onClick = onMarkAllRead, enabled = uiState.hasUnread) {
                        Text(stringResource(R.string.notifications_mark_all_read))
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                uiState.items.isEmpty() && uiState.isLoading ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))

                uiState.items.isEmpty() && uiState.hasError ->
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.notifications_error))
                        Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) {
                            Text(stringResource(R.string.notifications_retry))
                        }
                    }

                uiState.items.isEmpty() ->
                    Text(
                        text = stringResource(R.string.notifications_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )

                else ->
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(uiState.items, key = { it.id }) { item ->
                            NotificationRow(item = item, now = now, onClick = { onItemClick(item) })
                            HorizontalDivider(Modifier.padding(horizontal = 24.dp))
                        }
                    }
            }
        }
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
                .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        // 안 읽음 점. 읽은 줄도 같은 폭을 비워 글이 같은 줄에 맞게 해요
        Box(Modifier.width(20.dp).padding(top = 7.dp)) {
            if (item.isUnread) {
                Box(Modifier.size(8.dp).background(UnreadDotColor, CircleShape))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = item.body.ifBlank { item.title },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (item.isUnread) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                text = relativeTimeText(relativeTime(item.createdAt, now)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

// 안 읽음 점은 테마가 아직 없어 임시 색이에요 (#188에서 토큰으로)
private val UnreadDotColor = Color(0xFFE53935)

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
