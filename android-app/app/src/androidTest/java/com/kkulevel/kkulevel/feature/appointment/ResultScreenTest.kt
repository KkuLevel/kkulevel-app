package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResultScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val appointment = AppointmentDetail(
        id = 1, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
        place = "성수역 3번 출구", status = AppointmentStatus.RESULTED, inviteCode = "K7Q2MX", createdByMe = false,
        myLevel = 3, submittedCount = 3, participantCount = 3,
        participants = listOf(
            AppointmentParticipant(isMe = true, isCreator = false, submitted = true),
            AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "서연"),
        ),
    )

    private fun show(state: ResultUiState) = compose.setContent {
        KkuTheme {
            ResultScreen(
                state,
                image = { _, description, modifier, _ -> Box(modifier.semantics { contentDescription = description }) },
                onRegisterPhoto = { events += "register:$it" },
                onOpenLevel = { events += "level:$it" },
                onHome = { events += "home" },
                onRetry = { events += "retry" },
                onClose = { events += "close" },
            )
        }
    }

    @Test
    fun resultShowsMyLevelPhotoAndCountOnly() {
        show(
            ResultUiState(
                appointment = appointment, result = AppointmentResult(4, 3), loading = false,
                photoPaths = mapOf(4 to "/photos/1/image"), outfitPaths = emptyMap(),
            ),
        )

        compose.onNodeWithText("오늘의 추천").assertIsDisplayed()
        compose.onNodeWithText("Lv. 4").assertIsDisplayed()
        compose.onNodeWithText("확실히 차려입기").assertIsDisplayed()
        compose.onNodeWithContentDescription("Lv 4 내 사진").assertIsDisplayed()
        compose.onNodeWithContentDescription("내 선택 레벨 3").assertIsDisplayed()
        compose.onNodeWithContentDescription("추천 레벨 4").assertIsDisplayed()
        compose.onNodeWithText("성수역 3번 출구", substring = true).assertIsDisplayed()
        compose.onNodeWithText("참여자 3명의 꾸밈 기준을 반영했어요").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("내 사진 등록하기").assertDoesNotExist()
        compose.onNodeWithText("민지", substring = true).assertDoesNotExist()

        compose.onNodeWithText("확인").performClick()
        compose.onNodeWithContentDescription("닫기").performClick()

        assertEquals(listOf("close", "close"), events)
    }

    @Test
    fun missingPhotoShowsOutfitAndOpensRegistration() {
        show(
            ResultUiState(
                appointment = appointment, result = AppointmentResult(5, 3), loading = false,
                photoPaths = mapOf(5 to null), outfitPaths = mapOf(5 to "/outfits/5.jpg"),
            ),
        )

        compose.onNodeWithContentDescription("Lv 5 기준 착장").assertIsDisplayed()
        compose.onNodeWithText("기준 착장").assertIsDisplayed()
        compose.onNodeWithText("내 사진 등록하기").performScrollTo().performClick()

        assertEquals(listOf("register:5"), events)
    }

    @Test
    fun sameLevelKeepsBothMarkersAndOriginalChoice() {
        show(ResultUiState(appointment = appointment, result = AppointmentResult(3, 2), loading = false))

        compose.onNodeWithContentDescription("내 선택 레벨 3").assertIsDisplayed()
        compose.onNodeWithContentDescription("추천 레벨 3").assertIsDisplayed()
        compose.onNodeWithText("처음 선택한 레벨 그대로 입어 보세요").assertIsDisplayed()
        compose.onNodeWithText("참여자 2명의 꾸밈 기준을 반영했어요").assertIsDisplayed()
    }

    @Test
    fun lowerRecommendationUsesTheServerLevel() {
        show(ResultUiState(appointment = appointment, result = AppointmentResult(1, 3), loading = false))

        compose.onNodeWithText("Lv. 1").assertIsDisplayed()
        compose.onNodeWithText("처음 선택한 것보다 두 단계 더 편하게 입어 보세요").assertIsDisplayed()
    }

    @Test
    fun notSubmittedHasNoLevel() {
        show(ResultUiState(appointment = appointment, result = AppointmentResult(null, 2), loading = false))

        compose.onNodeWithText("레벨을 입력하지 않아서\n내 결과가 없어요").assertIsDisplayed()
        compose.onNodeWithText("참여자 2명의 꾸밈 기준을 반영했어요").assertIsDisplayed()
        compose.onNodeWithText("오늘의 추천").assertDoesNotExist()
    }

    @Test
    fun collectingSendsToLevelScreens() {
        show(ResultUiState(appointment = appointment.copy(status = AppointmentStatus.COLLECTING), loading = false))

        compose.onNodeWithText("아직 결과가 나오지 않았어요").assertIsDisplayed()
        compose.onNodeWithText("입력 현황 보기").performClick()

        assertEquals(listOf("level:true"), events)
    }

    @Test
    fun cancelledGoesHome() {
        show(ResultUiState(appointment = appointment.copy(status = AppointmentStatus.CANCELLED), loading = false))

        compose.onNodeWithText("취소된 약속이에요").assertIsDisplayed()
        compose.onNodeWithText("홈으로").performClick()

        assertEquals(listOf("home"), events)
    }

    @Test
    fun loadErrorRetries() {
        show(ResultUiState(loading = false, loadError = "인터넷 연결을 확인해 주세요"))

        compose.onNodeWithText("다시 불러오기").performClick()

        assertEquals(listOf("retry"), events)
    }
}
