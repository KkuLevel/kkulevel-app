package com.kkulevel.kkulevel.feature.extension

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.feature.friends.FriendBlocksRoute
import com.kkulevel.kkulevel.feature.friends.FriendsRoute
import com.kkulevel.kkulevel.feature.notifications.NotificationTarget
import com.kkulevel.kkulevel.feature.notifications.NotificationsRoute
import com.kkulevel.kkulevel.feature.settings.SettingsRoute
import com.kkulevel.kkulevel.feature.settings.account.EmailChangeRoute
import com.kkulevel.kkulevel.feature.settings.account.PasswordChangeRoute
import com.kkulevel.kkulevel.feature.settings.policy.PolicyDocument
import com.kkulevel.kkulevel.feature.settings.policy.PolicyRoute
import com.kkulevel.kkulevel.navigation.KkuNavigator
import com.kkulevel.kkulevel.navigation.KkuRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** 확장 화면 09 친구, 09-B 차단 목록, 11 알림, 12 설정과 12-A·12-B·12-C를 화면 이동에 이어 줘요 */
@Composable
internal fun ExtensionRoutes(
    route: KkuRoute,
    navigator: KkuNavigator,
    modifier: Modifier = Modifier,
    friendRefreshes: Flow<Unit> = emptyFlow(),
) {
    when (route) {
        KkuRoute.Friends -> FriendsRoute(
            onOpenBlocks = { navigator.open(KkuRoute.FriendBlocks) },
            modifier = modifier,
            refreshes = friendRefreshes,
        )

        KkuRoute.FriendBlocks -> FriendBlocksRoute(onBack = navigator::back, modifier = modifier)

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

        KkuRoute.Settings -> SettingsRoute(
            onBack = navigator::back,
            onChangeEmail = { navigator.open(KkuRoute.ChangeEmail) },
            onChangePassword = { navigator.open(KkuRoute.ChangePassword) },
            onOpenTerms = { navigator.open(KkuRoute.Terms) },
            onOpenPrivacy = { navigator.open(KkuRoute.Privacy) },
            modifier = modifier,
        )

        KkuRoute.ChangeEmail -> {
            val saved = stringResource(R.string.account_email_changed)
            EmailChangeRoute(onBack = navigator::back, onSaved = { navigator.backWithMessage(saved) }, modifier = modifier)
        }

        KkuRoute.ChangePassword -> {
            val saved = stringResource(R.string.account_password_changed)
            PasswordChangeRoute(onBack = navigator::back, onSaved = { navigator.backWithMessage(saved) }, modifier = modifier)
        }

        KkuRoute.Terms -> PolicyRoute(PolicyDocument.TERMS, onBack = navigator::back, modifier = modifier)
        KkuRoute.Privacy -> PolicyRoute(PolicyDocument.PRIVACY, onBack = navigator::back, modifier = modifier)

        else -> error("확장 화면이 아닌 경로예요: $route")
    }
}
