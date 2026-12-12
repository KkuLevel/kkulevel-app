package com.kkulevel.kkulevel.feature.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.friends.data.Friend
import com.kkulevel.kkulevel.feature.friends.data.FriendRequest
import com.kkulevel.kkulevel.feature.friends.data.SentFriendRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * 09 친구 화면의 진입점이에요. 하단 탭 바는 내비게이션(#189)이 감싸요.
 * [refreshes]가 올 때마다(앱이 켜져 있을 때 온 친구 요청 푸시) 목록을 다시 받아요
 */
@Composable
fun FriendsRoute(
    onOpenBlocks: () -> Unit,
    modifier: Modifier = Modifier,
    refreshes: Flow<Unit> = emptyFlow(),
    viewModel: FriendsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 탭 상태가 복원되거나 09-B에서 돌아오면 목록이 낡을 수 있어요. 다시 보일 때 화면은 그대로 두고 목록만 받아요
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    // 화면이 보이는 동안만 받아요. 다른 탭에 있을 때 온 푸시는 돌아올 때 ON_START가 받아요
    LaunchedEffect(refreshes, viewModel) { refreshes.collect { viewModel.onStart() } }
    FriendsScreen(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onAddClick = viewModel::onAddClick,
        onAddCodeChange = viewModel::onAddCodeChange,
        onAddSubmit = viewModel::onAddSubmit,
        onAddDismiss = viewModel::onAddDismiss,
        onAddNoticeShown = viewModel::onAddNoticeShown,
        onAccept = viewModel::onAccept,
        onDecline = viewModel::onDecline,
        onCancelSent = viewModel::onCancelSent,
        onOpenBlocks = onOpenBlocks,
        onDeleteClick = viewModel::onDeleteClick,
        onBlockClick = viewModel::onBlockClick,
        onConfirm = viewModel::onConfirm,
        onConfirmDismiss = viewModel::onConfirmDismiss,
        onActionErrorShown = viewModel::onActionErrorShown,
        onRefreshFailedShown = viewModel::onRefreshFailedShown,
        onRefreshRetry = viewModel::onRefreshRetry,
        onRetry = viewModel::load,
        modifier = modifier,
    )
}

@Composable
fun FriendsScreen(
    uiState: FriendsUiState,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onAddCodeChange: (String) -> Unit,
    onAddSubmit: () -> Unit,
    onAddDismiss: () -> Unit,
    onAddNoticeShown: () -> Unit,
    onAccept: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    onCancelSent: (Long) -> Unit,
    onOpenBlocks: () -> Unit,
    onDeleteClick: (Friend) -> Unit,
    onBlockClick: (Friend) -> Unit,
    onConfirm: () -> Unit,
    onConfirmDismiss: () -> Unit,
    onActionErrorShown: () -> Unit,
    onRefreshFailedShown: () -> Unit,
    onRefreshRetry: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Material 기본 글자 스타일(줄 높이 24sp)을 빼고 서체의 기본 줄 높이를 써요. 와이어프레임의 줄 높이가 "normal"이에요
    CompositionLocalProvider(LocalTextStyle provides TextStyle.Default) {
        FriendsContent(uiState, onQueryChange, onAddClick, onAddCodeChange, onAddSubmit, onAddDismiss, onAddNoticeShown, onAccept, onDecline, onCancelSent, onOpenBlocks, onDeleteClick, onBlockClick, onConfirm, onConfirmDismiss, onActionErrorShown, onRefreshFailedShown, onRefreshRetry, onRetry, modifier)
    }
}

@Composable
private fun FriendsContent(
    uiState: FriendsUiState,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onAddCodeChange: (String) -> Unit,
    onAddSubmit: () -> Unit,
    onAddDismiss: () -> Unit,
    onAddNoticeShown: () -> Unit,
    onAccept: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    onCancelSent: (Long) -> Unit,
    onOpenBlocks: () -> Unit,
    onDeleteClick: (Friend) -> Unit,
    onBlockClick: (Friend) -> Unit,
    onConfirm: () -> Unit,
    onConfirmDismiss: () -> Unit,
    onActionErrorShown: () -> Unit,
    onRefreshFailedShown: () -> Unit,
    onRefreshRetry: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val actionErrorMessage = uiState.actionError?.let { stringResource(it.messageRes()) }
    LaunchedEffect(uiState.actionError) {
        if (actionErrorMessage != null) {
            snackbarHostState.showSnackbar(actionErrorMessage)
            onActionErrorShown()
        }
    }
    val requestedMessage = stringResource(R.string.friends_add_requested)
    val becameFriendsMessage = stringResource(R.string.friends_add_became_friends)
    LaunchedEffect(uiState.addNotice) {
        val notice = uiState.addNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            if (notice == AddFriendNotice.BecameFriends) becameFriendsMessage else requestedMessage,
        )
        onAddNoticeShown()
    }
    val refreshFailedMessage = stringResource(R.string.friends_refresh_failed)
    val retryLabel = stringResource(R.string.friends_retry)
    LaunchedEffect(uiState.refreshFailed) {
        if (uiState.refreshFailed) {
            val result = snackbarHostState.showSnackbar(refreshFailedMessage, actionLabel = retryLabel)
            onRefreshFailedShown()
            if (result == SnackbarResult.ActionPerformed) onRefreshRetry()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(FriendsWireframeStyle.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            FriendsHeader(onAddClick = onAddClick)
            Spacer(Modifier.height(4.dp))
            SearchBox(
                value = uiState.query,
                onValueChange = onQueryChange,
                modifier = Modifier.padding(horizontal = FriendsWireframeStyle.BodyPadding),
            )
            when {
                uiState.isLoading -> CenterBox { CircularProgressIndicator(color = FriendsWireframeStyle.Accent) }
                uiState.loadFailed ->
                    CenterBox {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(R.string.friends_load_failed),
                                fontSize = 15.sp,
                                color = FriendsWireframeStyle.Text,
                            )
                            TextButton(onClick = onRetry) {
                                Text(stringResource(R.string.friends_retry), color = FriendsWireframeStyle.Accent)
                            }
                        }
                    }
                else ->
                    FriendsList(
                        uiState = uiState,
                        onAccept = onAccept,
                        onDecline = onDecline,
                        onCancelSent = onCancelSent,
                        onOpenBlocks = onOpenBlocks,
                        onDeleteClick = onDeleteClick,
                        onBlockClick = onBlockClick,
                    )
            }
        }
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    uiState.addDialog?.let { dialog ->
        AddFriendDialog(
            state = dialog,
            myFriendCode = uiState.myFriendCode,
            onCodeChange = onAddCodeChange,
            onSubmit = onAddSubmit,
            onDismiss = onAddDismiss,
        )
    }
    uiState.confirm?.let { confirm ->
        ConfirmDialog(confirm = confirm, onConfirm = onConfirm, onDismiss = onConfirmDismiss)
    }
}

@Composable
private fun FriendsHeader(onAddClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(FriendsWireframeStyle.HeaderHeight)
                .padding(horizontal = FriendsWireframeStyle.BodyPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.friends_title),
            fontSize = FriendsWireframeStyle.TitleSize,
            fontWeight = FontWeight.Bold,
            color = FriendsWireframeStyle.Text,
        )
        // 누르는 영역은 48dp 이상으로 두고 글자는 와이어프레임 크기대로 그려요
        Box(
            modifier =
                Modifier
                    .defaultMinSize(minHeight = 48.dp, minWidth = 48.dp)
                    .clickable(role = Role.Button, onClick = onAddClick),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = stringResource(R.string.friends_add),
                fontSize = FriendsWireframeStyle.AddSize,
                fontWeight = FontWeight.Medium,
                color = FriendsWireframeStyle.TextSub,
            )
        }
    }
}

@Composable
private fun SearchBox(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = interaction,
        textStyle = TextStyle(fontSize = FriendsWireframeStyle.SearchTextSize, color = FriendsWireframeStyle.Text),
        cursorBrush = SolidColor(FriendsWireframeStyle.Text),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(FriendsWireframeStyle.SearchHeight)
                        .background(FriendsWireframeStyle.Background, RoundedCornerShape(FriendsWireframeStyle.SearchRadius))
                        .border(
                            1.dp,
                            if (focused) FriendsWireframeStyle.Text else FriendsWireframeStyle.Border,
                            RoundedCornerShape(FriendsWireframeStyle.SearchRadius),
                        )
                        .padding(horizontal = FriendsWireframeStyle.SearchPadding),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        stringResource(R.string.friends_search_placeholder),
                        fontSize = FriendsWireframeStyle.SearchTextSize,
                        color = FriendsWireframeStyle.Gray,
                    )
                }
                inner()
            }
        },
    )
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun FriendsList(
    uiState: FriendsUiState,
    onAccept: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    onCancelSent: (Long) -> Unit,
    onOpenBlocks: () -> Unit,
    onDeleteClick: (Friend) -> Unit,
    onBlockClick: (Friend) -> Unit,
) {
    val requests = uiState.visibleRequests
    val sent = uiState.visibleSentRequests
    val friends = uiState.visibleFriends
    val searchEmpty = uiState.isSearching && requests.isEmpty() && sent.isEmpty() && friends.isEmpty()

    LazyColumn(contentPadding = PaddingValues(horizontal = FriendsWireframeStyle.BodyPadding)) {
        if (searchEmpty) {
            item { EmptyText(stringResource(R.string.friends_empty_search)) }
            return@LazyColumn
        }
        // 검색 중에는 맞는 것이 없는 구역을 숨겨요
        if (requests.isNotEmpty() || !uiState.isSearching) {
            item { SectionHeader(stringResource(R.string.friends_requests_header, requests.size)) }
            if (requests.isEmpty()) {
                item { EmptyText(stringResource(R.string.friends_empty_requests)) }
            }
            items(requests.size, key = { "request-${requests[it].requestId}" }) { index ->
                val request = requests[index]
                RequestRow(
                    request,
                    enabled = request.requestId !in uiState.pendingRequestIds,
                    showDivider = false,
                    onAccept = { onAccept(request.requestId) },
                    onDecline = { onDecline(request.requestId) },
                )
            }
        }
        // 보낸 요청은 없으면 구역째 숨겨요
        if (sent.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.friends_sent_header, sent.size)) }
            items(sent.size, key = { "sent-${sent[it].requestId}" }) { index ->
                val request = sent[index]
                SinglePillRow(
                    name = request.nickname,
                    subtitle = stringResource(R.string.friends_sent_subtitle),
                    pill = stringResource(R.string.friends_sent_cancel),
                    pillDescription = stringResource(R.string.friends_sent_cancel_description, request.nickname),
                    enabled = request.requestId !in uiState.pendingSentIds,
                    showDivider = false,
                    onClick = { onCancelSent(request.requestId) },
                )
            }
        }
        if (friends.isNotEmpty() || !uiState.isSearching) {
            item { SectionHeader(stringResource(R.string.friends_list_header, friends.size)) }
            if (friends.isEmpty()) {
                item { EmptyText(stringResource(R.string.friends_empty_friends)) }
            }
            items(friends.size, key = { "friend-${friends[it].userId}" }) { index ->
                val friend = friends[index]
                FriendRow(
                    friend,
                    showDivider = index < friends.lastIndex,
                    onDelete = { onDeleteClick(friend) },
                    onBlock = { onBlockClick(friend) },
                )
            }
        }
        if (!uiState.isSearching) {
            item { BlocksLinkRow(onClick = onOpenBlocks) }
        }
    }
}

/** 친구 목록 아래의 "차단 목록 ›" 행. 12 설정의 이동 행과 같은 모양이에요 */
@Composable
private fun BlocksLinkRow(onClick: () -> Unit) {
    // 행 높이 50은 아래 구분선까지 포함해요
    Column(
        Modifier
            .padding(top = FriendsWireframeStyle.SectionTop)
            .fillMaxWidth()
            .height(FriendsWireframeStyle.LinkRowHeight)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.friends_blocks_link),
                fontSize = FriendsWireframeStyle.LinkTextSize,
                color = FriendsWireframeStyle.Text,
            )
            Text(
                "›",
                fontSize = FriendsWireframeStyle.ChevronSize,
                color = FriendsWireframeStyle.Gray,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        RowDivider(show = true)
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        fontSize = FriendsWireframeStyle.SubtitleSize,
        color = FriendsWireframeStyle.Gray,
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
    )
}

@Composable
private fun RequestRow(
    request: FriendRequest,
    enabled: Boolean,
    showDivider: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Column {
        RowContent(request.nickname, stringResource(R.string.friends_request_subtitle)) {
            Row(horizontalArrangement = Arrangement.spacedBy(FriendsWireframeStyle.PillGap)) {
                Pill(
                    stringResource(R.string.friends_accept),
                    description = stringResource(R.string.friends_accept_description, request.nickname),
                    enabled = enabled,
                    filled = true,
                    onClick = onAccept,
                )
                Pill(
                    stringResource(R.string.friends_decline),
                    description = stringResource(R.string.friends_decline_description, request.nickname),
                    enabled = enabled,
                    filled = false,
                    onClick = onDecline,
                )
            }
        }
        RowDivider(showDivider)
    }
}

@Composable
private fun FriendRow(
    friend: Friend,
    showDivider: Boolean,
    onDelete: () -> Unit,
    onBlock: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val subtitle =
        if (friend.appointmentCount > 0) {
            stringResource(R.string.friends_appointment_count, friend.appointmentCount)
        } else {
            stringResource(R.string.friends_appointment_none)
        }
    Column {
        RowContent(friend.nickname, subtitle) {
            Box {
                val moreDescription = stringResource(R.string.friends_more, friend.nickname)
                Box(
                    modifier =
                        Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable(role = Role.Button) { menuOpen = true }
                            .semantics { contentDescription = moreDescription },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Text(
                        "···",
                        fontSize = FriendsWireframeStyle.MoreSize,
                        // 와이어프레임 서체의 점 간격에 맞춰 벌려요
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Bold,
                        color = FriendsWireframeStyle.Gray,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = FriendsWireframeStyle.Background,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.friends_menu_delete), color = FriendsWireframeStyle.Text) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.friends_menu_block), color = FriendsWireframeStyle.Text) },
                        onClick = {
                            menuOpen = false
                            onBlock()
                        },
                    )
                }
            }
        }
        RowDivider(showDivider)
    }
}

@Composable
private fun AddFriendDialog(
    state: AddFriendDialogState,
    myFriendCode: String,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FriendsWireframeStyle.Background,
        title = { Text(stringResource(R.string.friends_add_dialog_title), color = FriendsWireframeStyle.Text) },
        text = {
            Column {
                OutlinedTextField(
                    value = state.code,
                    onValueChange = onCodeChange,
                    singleLine = true,
                    label = { Text(stringResource(R.string.friends_add_dialog_label)) },
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedTextColor = FriendsWireframeStyle.Text,
                            unfocusedTextColor = FriendsWireframeStyle.Text,
                            focusedBorderColor = FriendsWireframeStyle.Text,
                            unfocusedBorderColor = FriendsWireframeStyle.Border,
                            focusedLabelColor = FriendsWireframeStyle.Text,
                            unfocusedLabelColor = FriendsWireframeStyle.Gray,
                            cursorColor = FriendsWireframeStyle.Text,
                        ),
                    isError = state.error != null,
                    supportingText = state.error?.let { { Text(stringResource(it.messageRes())) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (myFriendCode.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.friends_add_dialog_my_code, myFriendCode),
                        fontSize = FriendsWireframeStyle.SubtitleSize,
                        color = FriendsWireframeStyle.Gray,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = state.code.isNotBlank() && !state.isSubmitting) {
                Text(
                    stringResource(R.string.friends_add_dialog_submit),
                    color = if (state.code.isNotBlank() && !state.isSubmitting) FriendsWireframeStyle.Accent else FriendsWireframeStyle.Gray,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.friends_cancel), color = FriendsWireframeStyle.Text) } },
    )
}

private fun FriendActionError.messageRes(): Int =
    when (this) {
        FriendActionError.Failed -> R.string.friends_action_failed
        FriendActionError.RequestGone -> R.string.friends_request_gone
        FriendActionError.NotFriend -> R.string.friends_not_friend
    }

private fun AddFriendError.messageRes(): Int =
    when (this) {
        AddFriendError.NotFound -> R.string.friends_error_not_found
        AddFriendError.Self -> R.string.friends_error_self
        AddFriendError.AlreadyFriend -> R.string.friends_error_already_friend
        AddFriendError.RequestExists -> R.string.friends_error_request_exists
        AddFriendError.Network -> R.string.friends_error_network
    }

@Composable
private fun ConfirmDialog(confirm: FriendConfirm, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val name = confirm.friend.nickname
    val isDelete = confirm is FriendConfirm.Delete
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FriendsWireframeStyle.Background,
        title = {
            Text(
                stringResource(if (isDelete) R.string.friends_delete_title else R.string.friends_block_title, name),
                color = FriendsWireframeStyle.Text,
            )
        },
        text = {
            Text(
                stringResource(if (isDelete) R.string.friends_delete_body else R.string.friends_block_body),
                color = FriendsWireframeStyle.TextSub,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(if (isDelete) R.string.friends_delete_confirm else R.string.friends_block_confirm),
                    color = FriendsWireframeStyle.Accent,
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.friends_cancel), color = FriendsWireframeStyle.Text) } },
    )
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun FriendsScreenPreview() {
    MaterialTheme {
        FriendsScreen(
            uiState =
                FriendsUiState(
                    isLoading = false,
                    friends = listOf(Friend(12, "민지", 5), Friend(15, "하린", 0)),
                    requests = listOf(FriendRequest(1, 11, "지훈", "2026-12-09T10:00:00+09:00")),
                    sentRequests = listOf(SentFriendRequest(2, 22, "지우", "2026-12-11T18:30:00+09:00")),
                ),
            onQueryChange = {}, onAddClick = {}, onAddCodeChange = {}, onAddSubmit = {}, onAddDismiss = {}, onAddNoticeShown = {},
            onAccept = {}, onDecline = {}, onCancelSent = {}, onOpenBlocks = {}, onDeleteClick = {}, onBlockClick = {}, onConfirm = {},
            onConfirmDismiss = {}, onActionErrorShown = {}, onRefreshFailedShown = {}, onRefreshRetry = {}, onRetry = {},
        )
    }
}
