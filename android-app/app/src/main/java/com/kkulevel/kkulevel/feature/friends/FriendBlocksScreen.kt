package com.kkulevel.kkulevel.feature.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuErrorState
import com.kkulevel.kkulevel.core.designsystem.KkuLoadingState
import com.kkulevel.kkulevel.core.designsystem.KkuScreenHeader
import com.kkulevel.kkulevel.feature.friends.data.BlockedUser

/** 09-B 차단 목록 */
@Composable
fun FriendBlocksRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FriendBlocksViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 들어올 때는 ViewModel이 한 번 받고, 다른 화면에서 돌아와 다시 보일 때 새로 받아요
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    FriendBlocksScreen(
        uiState = uiState,
        onBack = onBack,
        onUnblock = viewModel::onUnblock,
        onActionErrorShown = viewModel::onActionErrorShown,
        onRetry = viewModel::load,
        modifier = modifier,
    )
}

@Composable
fun FriendBlocksScreen(
    uiState: FriendBlocksUiState,
    onBack: () -> Unit,
    onUnblock: (Long) -> Unit,
    onActionErrorShown: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val actionErrorMessage =
        when (uiState.actionError) {
            UnblockError.Failed -> stringResource(R.string.friends_action_failed)
            UnblockError.AlreadyUnblocked -> stringResource(R.string.friend_blocks_already_unblocked)
            null -> null
        }
    LaunchedEffect(uiState.actionError) {
        if (actionErrorMessage != null) {
            snackbarHostState.showSnackbar(actionErrorMessage)
            onActionErrorShown()
        }
    }

    // 09 친구 화면처럼 서체의 기본 줄 높이를 써요
    CompositionLocalProvider(LocalTextStyle provides TextStyle.Default) {
        Box(modifier = modifier.fillMaxSize().background(FriendsWireframeStyle.Background)) {
            Column(Modifier.fillMaxSize()) {
                KkuScreenHeader(stringResource(R.string.friend_blocks_title), onNavigate = onBack)
                Box(Modifier.fillMaxSize()) {
                    when {
                        uiState.isLoading ->
                            KkuLoadingState()
                        uiState.loadFailed ->
                            KkuErrorState(stringResource(R.string.friend_blocks_load_failed), onRetry, Modifier.align(Alignment.Center))
                        else -> BlockedList(uiState, onUnblock)
                    }
                }
            }
            SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun BlockedList(uiState: FriendBlocksUiState, onUnblock: (Long) -> Unit) {
    val blocked = uiState.blocked
    LazyColumn(contentPadding = PaddingValues(horizontal = FriendsWireframeStyle.BodyPadding)) {
        item { SectionHeader(stringResource(R.string.friend_blocks_header, blocked.size)) }
        if (blocked.isEmpty()) {
            item { EmptyBox() }
        }
        items(blocked.size, key = { "blocked-${blocked[it].userId}" }) { index ->
            val user = blocked[index]
            SinglePillRow(
                name = user.nickname,
                subtitle = blockedSubtitle(user),
                pill = stringResource(R.string.friend_blocks_unblock),
                pillDescription = stringResource(R.string.friend_blocks_unblock_description, user.nickname),
                enabled = user.userId !in uiState.pendingUserIds,
                // 와이어프레임은 마지막 행 아래에도 선이 있어요
                showDivider = true,
                onClick = { onUnblock(user.userId) },
            )
        }
        item {
            Text(
                stringResource(R.string.friend_blocks_notice),
                fontSize = FriendsWireframeStyle.NoticeSize,
                lineHeight = FriendsWireframeStyle.NoticeLineHeight,
                color = FriendsWireframeStyle.Gray,
                modifier = Modifier.padding(top = FriendsWireframeStyle.NoticeTop, bottom = FriendsWireframeStyle.BodyPadding),
            )
        }
    }
}

@Composable
private fun blockedSubtitle(user: BlockedUser): String {
    val date = blockedDate(user.blockedAt) ?: return stringResource(R.string.friend_blocks_subtitle_unknown)
    return stringResource(R.string.friend_blocks_subtitle, date.monthValue, date.dayOfMonth)
}

@Composable
private fun EmptyBox() {
    Column(
        Modifier
            .fillMaxWidth()
            .background(FriendsWireframeStyle.EmptyBox, RoundedCornerShape(FriendsWireframeStyle.EmptyBoxRadius))
            .padding(vertical = FriendsWireframeStyle.EmptyBoxPaddingV, horizontal = FriendsWireframeStyle.EmptyBoxPaddingH),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FriendsWireframeStyle.EmptyBoxGap),
    ) {
        Text(
            stringResource(R.string.friend_blocks_empty_title),
            fontSize = FriendsWireframeStyle.EmptyTitleSize,
            fontWeight = FontWeight.Medium,
            color = FriendsWireframeStyle.TextSub,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.friend_blocks_empty_body),
            fontSize = FriendsWireframeStyle.EmptyBodySize,
            color = FriendsWireframeStyle.Gray,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun FriendBlocksScreenPreview() {
    MaterialTheme {
        FriendBlocksScreen(
            uiState =
                FriendBlocksUiState(
                    isLoading = false,
                    blocked =
                        listOf(
                            BlockedUser(31, "준호", "2026-11-30T21:00:00+09:00"),
                            BlockedUser(30, "유나", "2026-11-02T12:00:00+09:00"),
                        ),
                ),
            onBack = {}, onUnblock = {}, onActionErrorShown = {}, onRetry = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun FriendBlocksScreenEmptyPreview() {
    MaterialTheme {
        FriendBlocksScreen(
            uiState = FriendBlocksUiState(isLoading = false),
            onBack = {}, onUnblock = {}, onActionErrorShown = {}, onRetry = {},
        )
    }
}
