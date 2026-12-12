package com.kkulevel.kkulevel.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuBottomSheet
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppointmentEntryTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun closingThePromptKeepsTheAppointmentDetailOnTheBackStack() {
        val detail = KkuRoute.AppointmentDetail(7, showNotificationPermission = true)
        compose.setContent {
            KkuTheme {
                KkuNavigation(
                    startDestination = HomeGraph,
                    shouldAskForNotifications = { true },
                    notificationPrompt = { close ->
                        KkuBottomSheet(onDismiss = close) {
                            Button(onClick = close) { Text("나중에") }
                        }
                    },
                ) { route, navigator, padding ->
                    val scope = rememberCoroutineScope()
                    when (route) {
                        KkuRoute.Home -> Button(
                            onClick = { navigator.open(KkuRoute.AppointmentCreate) },
                            modifier = Modifier.padding(padding),
                        ) { Text("약속 만들기") }

                        KkuRoute.AppointmentCreate -> Button(
                            onClick = { scope.launch { navigator.afterAppointmentEntry(7, AppointmentEntry.Created) } },
                            modifier = Modifier.padding(padding),
                        ) { Text("약속을 만들었어요") }

                        detail -> Button(
                            onClick = navigator::back,
                            modifier = Modifier.padding(padding),
                        ) { Text("약속 상세 7") }

                        else -> Unit
                    }
                }
            }
        }

        compose.onNodeWithText("약속 만들기").performClick()
        compose.onNodeWithText("약속을 만들었어요").performClick()
        compose.onNodeWithText("나중에").assertIsDisplayed().performClick()
        compose.onNodeWithText("나중에").assertDoesNotExist()
        compose.onNodeWithText("약속 상세 7").assertIsDisplayed().performClick()
        compose.onNodeWithText("약속 만들기").assertIsDisplayed()
    }

    @Test
    fun goingBackFromLevelInputAfterJoiningShowsTheAppointmentDetail() {
        compose.setContent {
            KkuTheme {
                KkuNavigation(
                    startDestination = HomeGraph,
                    shouldAskForNotifications = { false },
                    notificationPrompt = {},
                ) { route, navigator, padding ->
                    val scope = rememberCoroutineScope()
                    when (route) {
                        KkuRoute.Home -> Button(
                            onClick = { navigator.open(KkuRoute.AppointmentJoin()) },
                            modifier = Modifier.padding(padding),
                        ) { Text("초대 코드로 입장") }

                        is KkuRoute.AppointmentJoin -> Button(
                            onClick = { scope.launch { navigator.afterAppointmentEntry(7, AppointmentEntry.Joined) } },
                            modifier = Modifier.padding(padding),
                        ) { Text("참여했어요") }

                        KkuRoute.LevelInput(7) -> Button(
                            onClick = navigator::back,
                            modifier = Modifier.padding(padding),
                        ) { Text("레벨 입력 7") }

                        KkuRoute.AppointmentDetail(7) -> Button(
                            onClick = navigator::back,
                            modifier = Modifier.padding(padding),
                        ) { Text("약속 상세 7") }

                        else -> Unit
                    }
                }
            }
        }

        compose.onNodeWithText("초대 코드로 입장").performClick()
        compose.onNodeWithText("참여했어요").performClick()
        compose.onNodeWithText("레벨 입력 7").assertIsDisplayed().performClick()
        compose.onNodeWithText("약속 상세 7").assertIsDisplayed().performClick()
        compose.onNodeWithText("초대 코드로 입장").assertIsDisplayed()
    }
}
