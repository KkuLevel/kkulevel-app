// 임시: #189가 병합되면 지운다
package com.kkulevel.kkulevel.stub

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val StubFriendsAccent = Color(0xFFFF385C)
private val StubFriendsIconOff = Color(0xFFDDDDDD)
private val StubFriendsDivider = Color(0xFFEBEBEB)
private val StubFriendsText = Color(0xFF222222)
private val StubFriendsGray = Color(0xFF929292)

/** 하단 탭 바(홈/친구/마이) 틀을 흉내 내요. 홈과 마이는 글자만 있는 자리예요 */
@Composable
fun StubFriendsScaffold(
    selected: String,
    onSelect: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = StubFriendsDivider)
            // 높이는 내용에 맞춰요. 와이어프레임의 83dp는 아래 시스템 영역까지 더한 값이에요
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)) {
                listOf(StubFriendsTabHome, StubFriendsTabFriends, StubFriendsTabMy).forEach { tab ->
                    val isSelected = tab == selected
                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .semantics { this.selected = isSelected }
                                .clickable(role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .background(if (isSelected) StubFriendsAccent else StubFriendsIconOff, RoundedCornerShape(8.dp)),
                        )
                        Text(
                            tab,
                            style = TextStyle.Default,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) StubFriendsText else StubFriendsGray,
                        )
                    }
                }
            }
        }
    }
}

internal const val StubFriendsTabHome = "홈"
internal const val StubFriendsTabFriends = "친구"
internal const val StubFriendsTabMy = "마이"

@Composable
internal fun StubFriendsPlaceholder(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text, color = StubFriendsText) }
}
