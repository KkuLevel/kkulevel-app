package com.kkulevel.kkulevel.feature.friends

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.friends.data.Friend
import com.kkulevel.kkulevel.feature.friends.data.FriendRequest

/** 09 친구 화면의 진입점이에요. 하단 탭 바는 내비게이션(#189)이 감싸요 */
@Composable
fun FriendsRoute(modifier: Modifier = Modifier, viewModel: FriendsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FriendsScreen(
        uiState = uiState,
        onQueryChange = viewModel::onQueryChange,
        onAddClick = viewModel::onAddClick,
        onAddCodeChange = viewModel::onAddCodeChange,
        onAddSubmit = viewModel::onAddSubmit,
        onAddDismiss = viewModel::onAddDismiss,
        onAccept = viewModel::onAccept,
        onDecline = viewModel::onDecline,
        onDeleteClick = viewModel::onDeleteClick,
        onBlockClick = viewModel::onBlockClick,
        onConfirm = viewModel::onConfirm,
        onConfirmDismiss = viewModel::onConfirmDismiss,
        onActionFailedShown = viewModel::onActionFailedShown,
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
    onAccept: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    onDeleteClick: (Friend) -> Unit,
    onBlockClick: (Friend) -> Unit,
    onConfirm: () -> Unit,
    onConfirmDismiss: () -> Unit,
    onActionFailedShown: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val actionFailedMessage = stringResource(R.string.friends_action_failed)
    LaunchedEffect(uiState.actionFailed) {
        if (uiState.actionFailed) {
            snackbarHostState.showSnackbar(actionFailedMessage)
            onActionFailedShown()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FriendsHeader(onAddClick = onAddClick)
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                placeholder = { Text(stringResource(R.string.friends_search_placeholder)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
            when {
                uiState.isLoading -> CenterBox { CircularProgressIndicator() }
                uiState.loadFailed ->
                    CenterBox {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.friends_load_failed))
                            TextButton(onClick = onRetry) { Text(stringResource(R.string.friends_retry)) }
                        }
                    }
                else ->
                    FriendsList(
                        uiState = uiState,
                        onAccept = onAccept,
                        onDecline = onDecline,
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
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.friends_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = onAddClick) { Text(stringResource(R.string.friends_add)) }
    }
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
    onDeleteClick: (Friend) -> Unit,
    onBlockClick: (Friend) -> Unit,
) {
    val requests = uiState.visibleRequests
    val friends = uiState.visibleFriends
    val searchEmpty = uiState.isSearching && requests.isEmpty() && friends.isEmpty()

    LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp)) {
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
            items(requests, key = { "request-${it.requestId}" }) { request ->
                RequestRow(request, enabled = request.requestId !in uiState.pendingRequestIds, onAccept = { onAccept(request.requestId) }, onDecline = { onDecline(request.requestId) })
            }
        }
        if (friends.isNotEmpty() || !uiState.isSearching) {
            item {
                Spacer(Modifier.height(12.dp))
                SectionHeader(stringResource(R.string.friends_list_header, friends.size))
            }
            if (friends.isEmpty()) {
                item { EmptyText(stringResource(R.string.friends_empty_friends)) }
            }
            items(friends, key = { "friend-${it.userId}" }) { friend ->
                FriendRow(friend, onDelete = { onDeleteClick(friend) }, onBlock = { onBlockClick(friend) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
    )
}

@Composable
private fun Avatar() {
    Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape))
}

@Composable
private fun RequestRow(request: FriendRequest, enabled: Boolean, onAccept: () -> Unit, onDecline: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar()
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(request.nickname, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.friends_request_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val compact = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
        Button(onClick = onAccept, enabled = enabled, contentPadding = compact, modifier = Modifier.height(32.dp)) {
            Text(stringResource(R.string.friends_accept), style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.size(8.dp))
        OutlinedButton(onClick = onDecline, enabled = enabled, contentPadding = compact, modifier = Modifier.height(32.dp)) {
            Text(stringResource(R.string.friends_decline), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun FriendRow(friend: Friend, onDelete: () -> Unit, onBlock: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar()
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(friend.nickname, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text =
                    if (friend.appointmentCount > 0) {
                        stringResource(R.string.friends_appointment_count, friend.appointmentCount)
                    } else {
                        stringResource(R.string.friends_appointment_none)
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            val moreDescription = stringResource(R.string.friends_more, friend.nickname)
            TextButton(onClick = { menuOpen = true }, modifier = Modifier.semantics { contentDescription = moreDescription }) {
                Text("···", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.friends_menu_delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.friends_menu_block)) },
                    onClick = {
                        menuOpen = false
                        onBlock()
                    },
                )
            }
        }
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
        title = { Text(stringResource(R.string.friends_add_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = state.code,
                    onValueChange = onCodeChange,
                    singleLine = true,
                    label = { Text(stringResource(R.string.friends_add_dialog_label)) },
                    isError = state.error != null,
                    supportingText = state.error?.let { { Text(stringResource(it.messageRes())) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (myFriendCode.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.friends_add_dialog_my_code, myFriendCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = state.code.isNotBlank() && !state.isSubmitting) {
                Text(stringResource(R.string.friends_add_dialog_submit))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.friends_cancel)) } },
    )
}

private fun AddFriendError.messageRes(): Int =
    when (this) {
        AddFriendError.NotFound -> R.string.friends_error_not_found
        AddFriendError.Self -> R.string.friends_error_self
        AddFriendError.AlreadyFriend -> R.string.friends_error_already_friend
        AddFriendError.Network -> R.string.friends_error_network
    }

@Composable
private fun ConfirmDialog(confirm: FriendConfirm, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val name = confirm.friend.nickname
    val isDelete = confirm is FriendConfirm.Delete
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (isDelete) R.string.friends_delete_title else R.string.friends_block_title, name))
        },
        text = { Text(stringResource(if (isDelete) R.string.friends_delete_body else R.string.friends_block_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(if (isDelete) R.string.friends_delete_confirm else R.string.friends_block_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.friends_cancel)) } },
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
                ),
            onQueryChange = {}, onAddClick = {}, onAddCodeChange = {}, onAddSubmit = {}, onAddDismiss = {},
            onAccept = {}, onDecline = {}, onDeleteClick = {}, onBlockClick = {}, onConfirm = {},
            onConfirmDismiss = {}, onActionFailedShown = {}, onRetry = {},
        )
    }
}
