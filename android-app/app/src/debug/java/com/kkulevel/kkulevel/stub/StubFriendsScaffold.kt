// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** 하단 탭 바(홈/친구/마이) 틀을 흉내 내요. 홈과 마이는 글자만 있는 자리예요 */
@Composable
fun StubFriendsScaffold(
    selected: String,
    onSelect: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        bottomBar = {
            NavigationBar {
                listOf(StubFriendsTabHome, StubFriendsTabFriends, StubFriendsTabMy).forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selected,
                        onClick = { onSelect(tab) },
                        icon = {},
                        label = { Text(tab) },
                        alwaysShowLabel = true,
                    )
                }
            }
        },
    ) { padding -> Box(Modifier.fillMaxSize().padding(padding)) { content() } }
}

internal const val StubFriendsTabHome = "홈"
internal const val StubFriendsTabFriends = "친구"
internal const val StubFriendsTabMy = "마이"

@Composable
internal fun StubFriendsPlaceholder(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text) }
}
