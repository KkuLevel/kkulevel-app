// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.kkulevel.kkulevel.feature.friends.FriendsRoute

/** 탭 이동만 하는 가짜 내비게이션이에요 */
@Composable
fun StubFriendsNavGraph() {
    var tab by rememberSaveable { mutableStateOf(StubFriendsTabFriends) }
    StubFriendsScaffold(selected = tab, onSelect = { tab = it }) {
        when (tab) {
            StubFriendsTabFriends -> FriendsRoute()
            else -> StubFriendsPlaceholder(tab)
        }
    }
}
