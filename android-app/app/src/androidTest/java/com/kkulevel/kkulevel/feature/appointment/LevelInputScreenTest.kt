package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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
class LevelInputScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private val appointment = AppointmentDetail(
        id = 1, title = "토요일 성수 브런치", startsAt = OffsetDateTime.parse("2026-12-19T13:00+09:00"),
        place = "성수역 3번 출구", status = AppointmentStatus.COLLECTING, inviteCode = "K7Q2MX", createdByMe = false,
        myLevel = null, submittedCount = 1, participantCount = 2,
        participants = listOf(
            AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
            AppointmentParticipant(isMe = true, isCreator = false, submitted = false),
        ),
    )

    private fun show(state: LevelInputUiState) = compose.setContent {
        KkuTheme {
            LevelInputScreen(
                state,
                image = { _, description, modifier -> Box(modifier.semantics { contentDescription = description }) },
                onLevelChange = { events += "level:$it" },
                onSubmit = { events += "submit" },
                onOpenResult = { events += "result" },
                onRetry = { events += "retry" },
                onBack = { events += "back" },
            )
        }
    }

    @Test
    fun beforePickingSubmitIsOffAndOnlyProgressIsShown() {
        show(LevelInputUiState(appointment = appointment, loading = false, outfitPaths = emptyMap()))

        compose.onNodeWithText("레벨을 골라 주세요").assertIsDisplayed()
        compose.onNodeWithText("1/2 완료").assertIsDisplayed()
        compose.onNodeWithContentDescription("민지 완료").assertIsDisplayed()
        compose.onNodeWithContentDescription("나 입력 중").assertIsDisplayed()
        compose.onNode(hasText("이 레벨로 제출") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun referenceOutfitShowsBadgeWhenNoPhoto() {
        show(
            LevelInputUiState(
                appointment = appointment, loading = false, picked = 5,
                photoPaths = mapOf(5 to null), outfitPaths = mapOf(5 to "/outfits/5.jpg"),
            ),
        )

        compose.onNodeWithContentDescription("Lv 5 기준 착장").assertIsDisplayed()
        compose.onNodeWithText("기준 착장").assertIsDisplayed()
        compose.onNode(hasText("이 레벨로 제출") and hasClickAction()).assertIsEnabled().performClick()

        assertEquals(listOf("submit"), events)
    }

    @Test
    fun myPhotoHidesReferenceBadge() {
        show(
            LevelInputUiState(
                appointment = appointment, loading = false, picked = 3,
                photoPaths = mapOf(3 to "/photos/1/image"), outfitPaths = mapOf(3 to "/outfits/3.jpg"),
            ),
        )

        compose.onNodeWithContentDescription("Lv 3 내 사진").assertIsDisplayed()
        compose.onNodeWithText("기준 착장").assertDoesNotExist()
    }

    @Test
    fun submittedAppointmentOffersEdit() {
        val submitted = appointment.copy(
            myLevel = 4,
            participants = appointment.participants.map { if (it.isMe) it.copy(submitted = true) else it },
        )
        show(LevelInputUiState(appointment = submitted, loading = false, outfitPaths = emptyMap()))

        compose.onNodeWithText("이 레벨로 수정").assertIsDisplayed()
        compose.onNodeWithContentDescription("나 완료").assertIsDisplayed()
    }

    @Test
    fun resultedAppointmentOpensResult() {
        show(
            LevelInputUiState(
                appointment = appointment.copy(status = AppointmentStatus.RESULTED), loading = false,
                outfitPaths = emptyMap(),
            ),
        )

        compose.onNodeWithText("결과가 나온 약속이에요").assertIsDisplayed()
        compose.onNodeWithText("이 레벨로 제출").assertDoesNotExist()
        compose.onNodeWithText("결과 보기").performClick()

        assertEquals(listOf("result"), events)
    }

    @Test
    fun loadErrorRetries() {
        show(LevelInputUiState(loading = false, loadError = "인터넷 연결을 확인해 주세요"))

        compose.onNodeWithText("다시 불러오기").performClick()

        assertEquals(listOf("retry"), events)
    }
}
