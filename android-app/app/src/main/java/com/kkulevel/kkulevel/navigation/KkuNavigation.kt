package com.kkulevel.kkulevel.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.navigation
import androidx.navigation.toRoute
import com.kkulevel.kkulevel.R
import com.kkulevel.kkulevel.core.designsystem.KkuColors
import com.kkulevel.kkulevel.core.designsystem.KkuRadius
import com.kkulevel.kkulevel.core.designsystem.KkuSize
import com.kkulevel.kkulevel.core.designsystem.KkuSpacing
import com.kkulevel.kkulevel.core.designsystem.KkuText

@Composable
fun KkuNavigation(
    modifier: Modifier = Modifier,
    startDestination: Any = KkuRoute.Login,
    shouldAskForNotifications: suspend () -> Boolean = { false },
    notificationPrompt: @Composable (onFinished: () -> Unit) -> Unit = {},
    rootEffects: @Composable (navigator: KkuNavigator, appGraphActive: Boolean) -> Unit = { _, _ -> },
    screen: @Composable (KkuRoute, KkuNavigator, PaddingValues) -> Unit,
) {
    val controller = rememberNavController()
    val snackbars = remember { SnackbarHostState() }
    val shouldAsk by rememberUpdatedState(shouldAskForNotifications)
    val scope = rememberCoroutineScope()
    val navigator = remember(controller, snackbars, scope) { KkuNavigator(controller, snackbars, scope) { shouldAsk() } }
    val current by controller.currentBackStackEntryAsState()
    val destination = current?.destination
    val appGraphActive = destination?.let {
        it.hierarchyHasTab(KkuTab.Home) ||
            it.hierarchyHasTab(KkuTab.Friends) ||
            it.hierarchyHasTab(KkuTab.MyPage) ||
            it.hasRoute<KkuRoute.PhotoSource>() ||
            it.hasRoute<KkuRoute.PhotoRegister>()
    } == true
    rootEffects(navigator, appGraphActive)
    val selectedTab = when {
        current?.destination?.hasRoute<KkuRoute.Home>() == true -> KkuTab.Home
        current?.destination?.hasRoute<KkuRoute.Friends>() == true -> KkuTab.Friends
        current?.destination?.hasRoute<KkuRoute.MyPage>() == true -> KkuTab.MyPage
        else -> null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = { selectedTab?.let { KkuTabBar(it, navigator::selectTabForClick) } },
    ) { padding ->
        val content: @Composable (KkuRoute) -> Unit = { screen(it, navigator, padding) }
        NavHost(controller, startDestination = startDestination) {
            kkuScreen<KkuRoute.Login>(content)
            kkuScreen<KkuRoute.Signup>(content)
            kkuScreen<KkuRoute.Nickname>(content)
            kkuScreen<KkuRoute.OnboardingIntro>(content)
            kkuScreen<KkuRoute.OnboardingRate>(content)
            kkuScreen<KkuRoute.OnboardingDone>(content)
            navigation<HomeGraph>(startDestination = KkuRoute.Home) {
                kkuScreen<KkuRoute.Home>(content)
                kkuScreen<KkuRoute.AppointmentCreate>(content)
                kkuScreen<KkuRoute.AppointmentJoin>(content)
                kkuScreen<KkuRoute.AppointmentDetail> { detail ->
                    content(detail)
                    var showPrompt by rememberSaveable { mutableStateOf(detail.showNotificationPermission) }
                    if (showPrompt) notificationPrompt { showPrompt = false }
                }
                kkuScreen<KkuRoute.LevelInput>(content)
                kkuScreen<KkuRoute.LevelWaiting>(content)
                kkuScreen<KkuRoute.Result>(content)
                kkuScreen<KkuRoute.Feedback>(content)
                kkuScreen<KkuRoute.Notifications>(content)
            }
            navigation<FriendsGraph>(startDestination = KkuRoute.Friends) {
                kkuScreen<KkuRoute.Friends>(content)
                kkuScreen<KkuRoute.FriendBlocks>(content)
            }
            navigation<MyPageGraph>(startDestination = KkuRoute.MyPage) {
                kkuScreen<KkuRoute.MyPage>(content)
                kkuScreen<KkuRoute.PhotoManage>(content)
                kkuScreen<KkuRoute.Settings>(content)
                kkuScreen<KkuRoute.ChangeEmail>(content)
                kkuScreen<KkuRoute.ChangePassword>(content)
                kkuScreen<KkuRoute.Terms>(content)
                kkuScreen<KkuRoute.Privacy>(content)
            }
            kkuScreen<KkuRoute.PhotoSource>(content)
            kkuScreen<KkuRoute.PhotoRegister>(content)
        }
    }
}

private fun KkuNavigator.selectTabForClick(tab: KkuTab) = selectTab(tab)

private inline fun <reified T : KkuRoute> NavGraphBuilder.kkuScreen(
    noinline screen: @Composable (T) -> Unit,
) {
    composable<T> { entry: NavBackStackEntry -> screen(entry.toRoute<T>()) }
}

@Composable
fun KkuTabBar(selected: KkuTab, onSelect: (KkuTab) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding()) {
        HorizontalDivider(color = KkuColors.Divider)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            for (tab in KkuTab.entries) {
                val (label, symbol) = when (tab) {
                    KkuTab.Home -> "홈" to R.drawable.symbol_home_24
                    KkuTab.Friends -> "친구" to R.drawable.symbol_group_24
                    KkuTab.MyPage -> "마이" to R.drawable.symbol_person_24
                }
                val active = tab == selected
                Column(
                    Modifier.weight(1f).height(49.dp)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(top = KkuSpacing.Xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(KkuSpacing.Xxs, Alignment.CenterVertically),
                ) {
                    Box(
                        Modifier.size(KkuSize.Icon)
                            .background(if (active) colors.primary else KkuColors.MutedSurface, RoundedCornerShape(KkuRadius.Field)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(symbol), contentDescription = null,
                            modifier = Modifier.size(KkuSize.IconSmall),
                            tint = if (active) colors.onPrimary else KkuColors.MutedText,
                        )
                    }
                    Text(label, style = KkuText.Tab, color = if (active) KkuColors.Text else KkuColors.MutedText)
                }
            }
        }
    }
}
