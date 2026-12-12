package com.kkulevel.kkulevel.feature.appointment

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
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.ParticipantStatus
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppointmentJoinScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(state: AppointmentJoinUiState) = compose.setContent {
        KkuTheme {
            AppointmentJoinScreen(
                state,
                onCodeChange = { events += "code:$it" },
                onLookUp = { events += "lookUp" },
                onJoin = { events += "join" },
                onDecline = { events += "decline" },
                onOpenAppointment = { events += "open:$it" },
                onHome = { events += "home" },
                onClose = { events += "close" },
                onAssess = { events += "assess" },
                onDismissScale = { events += "dismiss" },
            )
        }
    }

    private fun invite(status: AppointmentStatus = AppointmentStatus.COLLECTING, myStatus: ParticipantStatus? = null) =
        InvitePreview(6, "지훈이랑 영화", OffsetDateTime.parse("2026-12-13T15:00+09:00"), "용산 CGV", status, 3, myStatus)

    @Test
    fun codeStepShowsErrorAndLooksUp() {
        show(AppointmentJoinUiState(code = "ZZZ999", codeError = "없는 초대 코드예요"))

        compose.onNodeWithText("초대 코드를 입력해 주세요").assertIsDisplayed()
        compose.onNodeWithText("없는 초대 코드예요").assertIsDisplayed()
        compose.onNode(hasText("확인") and hasClickAction()).assertIsEnabled().performClick()

        assertEquals(listOf("lookUp"), events)
    }

    @Test
    fun invitePreviewJoinsOrDeclines() {
        show(AppointmentJoinUiState(code = "ABC123", preview = invite()))

        compose.onNodeWithText("약속에 초대받았어요").assertIsDisplayed()
        compose.onNodeWithText("12.13 (일) 오후 3:00").assertIsDisplayed()
        compose.onNodeWithContentDescription("참여자 3명").assertIsDisplayed()
        compose.onNodeWithText("참여하고 레벨 입력").performClick()
        compose.onNodeWithText("거절").performClick()

        assertEquals(listOf("join", "decline"), events)
    }

    @Test
    fun alreadyJoinedOpensAppointment() {
        show(AppointmentJoinUiState(code = "K7Q2MX", preview = invite(myStatus = ParticipantStatus.JOINED)))

        compose.onNodeWithText("이미 참여 중인 약속이에요").assertIsDisplayed()
        compose.onNodeWithText("거절").assertDoesNotExist()
        compose.onNodeWithText("참여하면", substring = true).assertDoesNotExist()
        compose.onNodeWithText("약속 보기").performClick()

        assertEquals(listOf("open:6"), events)
    }

    @Test
    fun closedAppointmentOnlyGoesHome() {
        show(AppointmentJoinUiState(code = "ELJ23R", preview = invite(status = AppointmentStatus.RESULTED)))

        compose.onNodeWithText("결과가 나온 약속이에요").assertIsDisplayed()
        compose.onNode(hasText("참여하고 레벨 입력") and hasClickAction()).assertIsNotEnabled()
        compose.onNodeWithText("홈으로").performClick()

        assertEquals(listOf("home"), events)
    }

    @Test
    fun scaleRequiredDialogOffersAssessment() {
        show(AppointmentJoinUiState(code = "ABC123", preview = invite(), needsScale = true))

        compose.onNodeWithText("평가하러 가기").performClick()

        assertEquals(listOf("assess"), events)
    }
}
