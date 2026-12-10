// 임시: #189(내비게이션)와 #197(푸시 라우팅)이 병합되면 지운다
package com.kkulevel.kkulevel.stub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kkulevel.kkulevel.feature.notifications.NotificationTarget
import com.kkulevel.kkulevel.feature.notifications.NotificationsRoute
import kotlinx.serialization.Serializable

@Serializable private data object StubNotificationsHome

@Serializable private data object StubNotificationsList

@Serializable private data class StubNotificationsPlaceholder(val label: String)

/** 03 홈(종 아이콘) -> 11 알림 -> 05/06/07/09 자리 화면. 뒤로 가기가 동작해요 */
@Composable
fun StubNotificationsNavGraph(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = StubNotificationsHome) {
        composable<StubNotificationsHome> {
            StubNotificationsHomeScreen(onBellClick = { navController.navigate(StubNotificationsList) })
        }
        composable<StubNotificationsList> {
            NotificationsRoute(
                onBack = { navController.popBackStack() },
                onOpen = { navController.navigate(StubNotificationsPlaceholder(it.stubLabel())) },
            )
        }
        composable<StubNotificationsPlaceholder> { entry ->
            StubNotificationsPlaceholderScreen(
                label = entry.toRoute<StubNotificationsPlaceholder>().label,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun NotificationTarget.stubLabel(): String =
    when (this) {
        is NotificationTarget.LevelInput -> "05 레벨 입력 · 약속 $appointmentId"
        is NotificationTarget.Result -> "06 결과 · 약속 $appointmentId"
        is NotificationTarget.Feedback -> "07 피드백 · 약속 $appointmentId"
        NotificationTarget.Friends -> "09 친구"
    }

@Composable
private fun StubNotificationsHomeScreen(onBellClick: () -> Unit) {
    Row(
        Modifier.fillMaxSize().background(Color.White).statusBarsPadding().padding(24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text("03 홈 (임시)", style = MaterialTheme.typography.titleLarge)
        // 아이콘 의존성(material-icons-extended)이 없어 글자로 대신해요
        Button(onClick = onBellClick) { Text("종 알림") }
    }
}

@Composable
private fun StubNotificationsPlaceholderScreen(
    label: String,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Color.White).statusBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge)
        Button(onClick = onBack) { Text("뒤로") }
    }
}
