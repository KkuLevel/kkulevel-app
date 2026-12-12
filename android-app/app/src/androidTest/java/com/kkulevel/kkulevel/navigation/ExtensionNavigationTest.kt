package com.kkulevel.kkulevel.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isSelectable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.push.PushTarget
import com.kkulevel.kkulevel.push.open
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExtensionNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show() = compose.setContent {
        KkuTheme {
            KkuNavigation(startDestination = HomeGraph) { route, navigator, padding ->
                val modifier = Modifier.padding(padding)
                when (route) {
                    KkuRoute.Home -> Button({ navigator.open(KkuRoute.Notifications) }, modifier) { Text("03 종") }
                    KkuRoute.AppointmentCreate -> Text("04 약속 만들기", modifier)
                    KkuRoute.Notifications -> Button({ navigator.back() }, modifier) { Text("11 뒤로") }
                    KkuRoute.Friends -> Button({ navigator.open(KkuRoute.FriendBlocks) }, modifier) { Text("09 차단 목록") }
                    KkuRoute.FriendBlocks -> Button({ navigator.back() }, modifier) { Text("09-B 뒤로") }
                    KkuRoute.MyPage -> Button({ navigator.open(KkuRoute.Settings) }, modifier) { Text("08-A 설정") }
                    KkuRoute.Settings -> Button({ navigator.back() }, modifier) { Text("12 뒤로") }
                    is KkuRoute.LevelInput -> Button({ navigator.back() }, modifier) { Text("06 뒤로") }
                    else -> Unit
                }
            }
        }
    }

    @Test
    fun tabBarShowsHomeFriendsAndMyInOrderWithTheCurrentTabSelected() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    Text(route.toString(), Modifier.padding(padding))
                }
            }
        }
        val tabs = compose.onAllNodes(isSelectable())
        tabs.assertCountEquals(3)
        tabs[0].assertTextContains("홈").assertIsSelected()
        tabs[1].assertTextContains("친구").assertIsNotSelected()
        tabs[2].assertTextContains("마이").assertIsNotSelected()

        compose.runOnIdle { navigator.selectTab(KkuTab.Friends) }
        compose.onAllNodes(isSelectable())[0].assertIsNotSelected()
        compose.onAllNodes(isSelectable())[1].assertIsSelected()
    }

    @Test
    fun appGraphIsActiveOnTheFriendsTab() {
        var active = false
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(
                    startDestination = HomeGraph,
                    rootEffects = { _, appGraphActive -> active = appGraphActive },
                ) { _, nav, _ -> navigator = nav }
            }
        }
        compose.runOnIdle { navigator.selectTab(KkuTab.Friends) }
        compose.waitForIdle()
        assertTrue(active)
    }

    @Test
    fun systemBackFromTheFriendsTabReturnsHome() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    Text(route.toString(), Modifier.padding(padding))
                }
            }
        }
        compose.runOnIdle { navigator.selectTab(KkuTab.Friends) }
        compose.onNodeWithText("Friends", substring = true).assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Home", substring = true).assertIsDisplayed()
    }

    @Test
    fun friendsTabKeepsTheOtherTabsBackStacks() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    Text(route.toString(), Modifier.padding(padding))
                }
            }
        }
        compose.runOnIdle { navigator.open(KkuRoute.AppointmentCreate) }
        compose.onNodeWithText("AppointmentCreate", substring = true).assertIsDisplayed()

        compose.runOnIdle { navigator.selectTab(KkuTab.Friends) }
        compose.onNodeWithText("Friends", substring = true).assertIsDisplayed()
        compose.runOnIdle { navigator.selectTab(KkuTab.MyPage) }
        compose.onNodeWithText("MyPage", substring = true).assertIsDisplayed()
        compose.runOnIdle { navigator.selectTab(KkuTab.Home) }
        compose.onNodeWithText("AppointmentCreate", substring = true).assertIsDisplayed()
    }

    @Test
    fun settingsOpensEachAccountAndPolicyScreenAndBackReturnsSettings() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = MyPageGraph) { route, nav, padding ->
                    navigator = nav
                    val modifier = Modifier.padding(padding)
                    when (route) {
                        KkuRoute.Settings -> Text("12 설정", modifier)
                        KkuRoute.ChangeEmail, KkuRoute.ChangePassword, KkuRoute.Terms, KkuRoute.Privacy ->
                            Button({ nav.back() }, modifier) { Text("$route 뒤로") }
                        else -> Text(route.toString(), modifier)
                    }
                }
            }
        }
        compose.runOnIdle { navigator.open(KkuRoute.Settings) }
        for (route in listOf(KkuRoute.ChangeEmail, KkuRoute.ChangePassword, KkuRoute.Terms, KkuRoute.Privacy)) {
            compose.runOnIdle { navigator.open(route) }
            compose.onNodeWithText("$route 뒤로").assertIsDisplayed()
            compose.onNodeWithText("마이").assertDoesNotExist()
            compose.onNodeWithText("$route 뒤로").performClick()
            compose.onNodeWithText("12 설정").assertIsDisplayed()
        }
    }

    @Test
    fun backWithMessageReturnsToSettingsAndShowsTheSnackbar() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = MyPageGraph) { route, nav, padding ->
                    navigator = nav
                    val modifier = Modifier.padding(padding)
                    when (route) {
                        KkuRoute.Settings -> Text("12 설정", modifier)
                        KkuRoute.ChangePassword ->
                            Button({ nav.backWithMessage("비밀번호를 바꿨어요") }, modifier) { Text("12-B 저장") }
                        else -> Text(route.toString(), modifier)
                    }
                }
            }
        }
        compose.runOnIdle { navigator.open(KkuRoute.Settings) }
        compose.runOnIdle { navigator.open(KkuRoute.ChangePassword) }
        compose.onNodeWithText("12-B 저장").performClick()
        compose.onNodeWithText("12 설정").assertIsDisplayed()
        compose.onNodeWithText("비밀번호를 바꿨어요").assertIsDisplayed()
    }

    @Test
    fun bellOpensNotificationsWithoutTabBarAndBackReturnsHome() {
        show()
        compose.onNodeWithText("03 종").performClick()
        compose.onNodeWithText("11 뒤로").assertIsDisplayed()
        compose.onNodeWithText("친구").assertDoesNotExist()
        compose.onNodeWithText("11 뒤로").performClick()
        compose.onNodeWithText("03 종").assertIsDisplayed()
        compose.onNodeWithText("친구").assertIsDisplayed()
    }

    @Test
    fun friendRequestNotificationOpensTheFriendsTabAndLeavesHomeClean() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    Text(route.toString(), Modifier.padding(padding))
                }
            }
        }
        compose.runOnIdle { navigator.open(KkuRoute.Notifications) }
        compose.runOnIdle { navigator.openFriendsFromNotifications() }
        compose.onNodeWithText("Friends", substring = true).assertIsDisplayed()
        compose.onNodeWithText("친구").assertIsDisplayed()

        compose.runOnIdle { navigator.selectTab(KkuTab.Home) }
        compose.onNodeWithText("Home", substring = true).assertIsDisplayed()
    }

    @Test
    fun friendRequestPushFromADeepHomeScreenSwitchesTabsAndKeepsHome() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    Text(route.toString(), Modifier.padding(padding))
                }
            }
        }
        compose.runOnIdle { navigator.open(KkuRoute.LevelInput(7)) }
        compose.onNodeWithText("LevelInput", substring = true).assertIsDisplayed()

        compose.runOnIdle { navigator.open(PushTarget.Friends) }
        compose.onNodeWithText("Friends", substring = true).assertIsDisplayed()
        compose.onNodeWithText("친구").assertIsSelected()

        // 탭 바에서 홈을 누를 때처럼 하던 화면이 그대로 돌아와요
        compose.runOnIdle { navigator.selectTab(KkuTab.Home) }
        compose.onNodeWithText("LevelInput", substring = true).assertIsDisplayed()
    }

    @Test
    fun friendRequestPushOnTheFriendsTabStaysOnFriends() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    Text(route.toString(), Modifier.padding(padding))
                }
            }
        }
        compose.runOnIdle { navigator.selectTab(KkuTab.Friends) }
        compose.onNodeWithText("Friends", substring = true).assertIsDisplayed()

        compose.runOnIdle { navigator.open(PushTarget.Friends) }
        compose.onNodeWithText("Friends", substring = true).assertIsDisplayed()
        compose.onNodeWithText("친구").assertIsSelected()

        compose.runOnIdle { navigator.selectTab(KkuTab.Home) }
        compose.onNodeWithText("Home", substring = true).assertIsDisplayed()
    }

    @Test
    fun notificationRouteTargetBacksOutToNotifications() {
        lateinit var navigator: KkuNavigator
        compose.setContent {
            KkuTheme {
                KkuNavigation(startDestination = HomeGraph) { route, nav, padding ->
                    navigator = nav
                    when (route) {
                        is KkuRoute.LevelInput -> Button({ nav.back() }, Modifier.padding(padding)) { Text("06 뒤로") }
                        else -> Text(route.toString(), Modifier.padding(padding))
                    }
                }
            }
        }
        compose.runOnIdle { navigator.open(KkuRoute.Notifications) }
        compose.runOnIdle { navigator.open(KkuRoute.LevelInput(7)) }
        compose.onNodeWithText("06 뒤로").performClick()
        compose.onNodeWithText("Notifications", substring = true).assertIsDisplayed()
    }

    @Test
    fun settingsOpensFromMyWithoutTabBarAndBackReturnsMy() {
        show()
        compose.onNodeWithText("마이").performClick()
        compose.onNodeWithText("08-A 설정").performClick()
        compose.onNodeWithText("12 뒤로").assertIsDisplayed()
        compose.onNodeWithText("마이").assertDoesNotExist()
        compose.onNodeWithText("12 뒤로").performClick()
        compose.onNodeWithText("08-A 설정").assertIsDisplayed()
    }

    @Test
    fun blocksOpenFromFriendsWithoutTabBarAndBackReturnsFriends() {
        show()
        compose.onNodeWithText("친구").performClick()
        compose.onNodeWithText("09 차단 목록").performClick()
        compose.onNodeWithText("09-B 뒤로").assertIsDisplayed()
        compose.onNodeWithText("친구").assertDoesNotExist()
        compose.onNodeWithText("09-B 뒤로").performClick()
        compose.onNodeWithText("09 차단 목록").assertIsDisplayed()
        compose.onNodeWithText("친구").assertIsDisplayed()
    }
}
