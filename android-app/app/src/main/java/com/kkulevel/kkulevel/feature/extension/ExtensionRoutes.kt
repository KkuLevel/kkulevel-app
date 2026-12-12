package com.kkulevel.kkulevel.feature.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.kkulevel.kkulevel.feature.friends.FriendsRoute
import com.kkulevel.kkulevel.feature.notifications.NotificationTarget
import com.kkulevel.kkulevel.feature.notifications.NotificationsRoute
import com.kkulevel.kkulevel.feature.settings.SettingsRoute
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import kotlinx.coroutines.launch

/** 확장 화면 09 친구, 11 알림, 12 설정을 화면 이동에 이어 줘요 */
@Composable
internal fun ExtensionRoutes(route: KkuRoute, navigator: KkuNavigator, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    when (route) {
        KkuRoute.Friends -> FriendsRoute(modifier)

        KkuRoute.Notifications -> NotificationsRoute(
            onBack = navigator::back,
            onOpen = { target ->
                when (target) {
                    is NotificationTarget.Route -> navigator.open(target.route)
                    NotificationTarget.Friends -> navigator.openFriendsFromNotifications()
                }
            },
            modifier = modifier,
        )

        KkuRoute.Settings -> {
            // 이메일·비밀번호 변경과 약관 화면은 아직 없어서 안내만 띄워요
            val notReady = {
                scope.launch {
                    navigator.snackbars.currentSnackbarData?.dismiss()
                    navigator.showMessage("준비 중이에요")
                }
                Unit
            }
            SettingsRoute(
                onBack = navigator::back,
                onChangeEmail = notReady,
                onChangePassword = notReady,
                onOpenTerms = notReady,
                onOpenPrivacy = notReady,
                modifier = modifier,
            )
        }

        else -> error("확장 화면이 아닌 경로예요: $route")
    }
}
