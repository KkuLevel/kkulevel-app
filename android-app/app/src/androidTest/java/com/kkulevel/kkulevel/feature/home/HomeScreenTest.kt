package com.kkulevel.kkulevel.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuAppointmentStatus
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.navigation.KkuRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<KkuRoute>()

    private fun show(state: HomeUiState) = compose.setContent {
        KkuTheme { HomeScreen(state, { opened += it }, {}, {}) }
    }

    private fun card(id: Long, title: String, status: KkuAppointmentStatus, destination: KkuRoute) =
        HomeCard(id, title, "12.14 (월) 오전 11:30", 2, status, 1, destination)

    @Test
    fun cardsBannerAndAddButtonOpenTheirScreens() {
        show(
            HomeUiState(
                HomeAppointments.Loaded(
                    upcoming = listOf(
                        card(1, "토요일 성수 브런치", KkuAppointmentStatus.MyInputNeeded, KkuRoute.LevelInput(1)),
                        card(2, "동아리 회식", KkuAppointmentStatus.WaitingForOthers, KkuRoute.LevelWaiting(2)),
                    ),
                    past = listOf(card(3, "을지로 저녁", KkuAppointmentStatus.Resulted, KkuRoute.Result(3))),
                ),
                HomeBanner(3, "어제 '을지로 저녁' 어땠어요? 피드백 남기기"),
                feedbackLevels = mapOf(3L to 4),
            ),
        )

        compose.onNodeWithText("다가오는 약속").assertIsDisplayed()
        compose.onNodeWithText("지난 약속").assertIsDisplayed()
        compose.onNodeWithText("레벨 선택하기").performClick()
        compose.onNodeWithText("동아리 회식").performClick()
        compose.onNodeWithText("을지로 저녁").performClick()
        compose.onNodeWithText("내 추천   Lv. 4  ·  확실히 차려입기").assertExists()
        compose.onNodeWithText("피드백 남기기").performClick()
        compose.onNodeWithText("어제 '을지로 저녁' 어땠어요? 피드백 남기기").performClick()
        compose.onNodeWithContentDescription("약속 추가").performClick()
        compose.onNodeWithText("초대 코드로 입장").assertIsDisplayed().performClick()
        compose.onNodeWithText("초대 코드로 입장").assertDoesNotExist()
        compose.onNodeWithContentDescription("약속 추가").performClick()
        compose.onNodeWithText("약속 만들기").performClick()

        assertEquals(
            listOf(
                KkuRoute.LevelInput(1),
                KkuRoute.LevelWaiting(2),
                KkuRoute.Result(3),
                KkuRoute.Feedback(3),
                KkuRoute.Feedback(3),
                KkuRoute.AppointmentJoin(),
                KkuRoute.AppointmentCreate,
            ),
            opened,
        )
    }

    @Test
    fun emptyAccountShowsFirstAppointmentButtons() {
        show(HomeUiState(HomeAppointments.Loaded(emptyList(), emptyList())))

        compose.onNodeWithText("아직 약속이 없어요").assertIsDisplayed()
        compose.onNodeWithContentDescription("약속 추가").assertDoesNotExist()
        compose.onNodeWithText("첫 약속 만들기").performClick()
        compose.onNodeWithText("초대 코드로 입장").performClick()

        assertEquals(listOf(KkuRoute.AppointmentCreate, KkuRoute.AppointmentJoin()), opened)
    }

    @Test
    fun emptyAccountCanPullToRefresh() {
        var refreshes = 0
        compose.setContent {
            KkuTheme {
                HomeScreen(HomeUiState(HomeAppointments.Loaded(emptyList(), emptyList())), {}, {}, { refreshes++ })
            }
        }

        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.2f, endY = height * 0.8f) }

        compose.runOnIdle { assertEquals(1, refreshes) }
    }

    @Test
    fun loadFailureShowsMessageAndRetry() {
        var retried = 0
        compose.setContent {
            KkuTheme { HomeScreen(HomeUiState(HomeAppointments.Error("인터넷 연결을 확인해 주세요")), {}, { retried++ }, {}) }
        }

        compose.onNodeWithText("인터넷 연결을 확인해 주세요").assertIsDisplayed()
        compose.onNodeWithText("다시 불러오기").performClick()

        assertEquals(1, retried)
    }
}
