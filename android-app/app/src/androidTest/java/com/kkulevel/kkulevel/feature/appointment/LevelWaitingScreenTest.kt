package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LevelWaitingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val appointment = AppointmentDetail(
        id = 1, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
        place = "성수역 3번 출구", status = AppointmentStatus.COLLECTING, inviteCode = "K7Q2MX", createdByMe = false,
        myLevel = 3, submittedCount = 2, participantCount = 3,
        participants = listOf(
            AppointmentParticipant(isMe = true, isCreator = false, submitted = true),
            AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = "서연"),
        ),
    )

    private fun show(state: LevelWaitingUiState) = compose.setContent {
        KkuTheme {
            LevelWaitingScreen(
                state,
                onRefresh = { events += "refresh" },
                onRetry = { events += "retry" },
                onOpenResult = { events += "result" },
                onEdit = { events += "edit" },
                onHome = { events += "home" },
                onBack = { events += "back" },
            )
        }
    }

    @Test
    fun submittedShowsMyLevelProgressAndEdit() {
        show(LevelWaitingUiState(appointment, loading = false))

        compose.onNodeWithText("제출했어요").assertIsDisplayed()
        compose.onNodeWithText("내가 고른 레벨 3").assertIsDisplayed()
        compose.onNodeWithText("2/3 완료").assertIsDisplayed()
        compose.onNodeWithContentDescription("나 완료").assertIsDisplayed()
        compose.onNodeWithContentDescription("서연 대기").assertIsDisplayed()
        compose.onNodeWithText("결과 보기").assertDoesNotExist()

        compose.onNodeWithText("레벨 수정하기").performClick()
        compose.onNodeWithText("홈으로").performClick()

        assertEquals(listOf("edit", "home"), events)
    }

    @Test
    fun notSubmittedOffersInput() {
        val notSubmitted = appointment.copy(
            myLevel = null,
            submittedCount = 1,
            participants = appointment.participants.map { if (it.isMe) it.copy(submitted = false) else it },
        )
        show(LevelWaitingUiState(notSubmitted, loading = false))

        compose.onNodeWithText("아직 레벨을 내지 않았어요").assertIsDisplayed()
        compose.onNodeWithText("내가 고른 레벨", substring = true).assertDoesNotExist()
        compose.onNodeWithText("레벨 입력하기").performClick()

        assertEquals(listOf("edit"), events)
    }

    @Test
    fun resultedOpensResultAndHidesEdit() {
        show(LevelWaitingUiState(appointment.copy(status = AppointmentStatus.RESULTED), loading = false))

        compose.onNodeWithText("결과가 나왔어요").assertIsDisplayed()
        compose.onNodeWithText("결과가 나온 약속이에요").assertIsDisplayed()
        compose.onNodeWithText("레벨 수정하기").assertDoesNotExist()
        compose.onNodeWithText("홈으로").assertDoesNotExist()
        compose.onNodeWithText("결과 보기").performClick()

        assertEquals(listOf("result"), events)
    }

    @Test
    fun cancelledOnlyGoesHome() {
        show(LevelWaitingUiState(appointment.copy(status = AppointmentStatus.CANCELLED), loading = false))

        compose.onNodeWithText("취소된 약속이에요").assertIsDisplayed()
        compose.onNodeWithText("레벨 수정하기").assertDoesNotExist()
        compose.onNodeWithText("결과 보기").assertDoesNotExist()
        compose.onNodeWithText("홈으로").performClick()

        assertEquals(listOf("home"), events)
    }

    @Test
    fun loadErrorRetries() {
        show(LevelWaitingUiState(loading = false, loadError = "인터넷 연결을 확인해 주세요"))

        compose.onNodeWithText("다시 불러오기").performClick()

        assertEquals(listOf("retry"), events)
    }
}
