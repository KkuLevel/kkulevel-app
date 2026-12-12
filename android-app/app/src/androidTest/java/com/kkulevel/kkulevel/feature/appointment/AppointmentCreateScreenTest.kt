package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppointmentCreateScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 11)
    private val submitButton = hasText("약속 만들기") and hasClickAction()

    @Test
    fun buttonTurnsOnOnlyAfterNameDateAndTime() {
        var state by mutableStateOf(AppointmentCreateUiState())
        var submitted = 0
        compose.setContent {
            KkuTheme {
                AppointmentCreateScreen(
                    state, today, { state = state.copy(form = it) }, { submitted++ }, {}, {}, {},
                )
            }
        }

        compose.onNodeWithContentDescription("날짜 선택 안 함", substring = true).assertIsDisplayed()
        compose.onNode(submitButton).assertIsNotEnabled()
        compose.onNodeWithContentDescription("약속 이름").performTextInput("토요일 성수 브런치")
        compose.onNode(submitButton).assertIsNotEnabled()

        state = state.copy(form = state.form.copy(date = LocalDate.of(2026, 12, 13), time = LocalTime.of(13, 0)))
        compose.onNodeWithContentDescription("날짜 12.13 (일)").assertIsDisplayed()
        compose.onNodeWithContentDescription("시간 오후 1:00").assertIsDisplayed()
        compose.onNode(submitButton).assertIsEnabled().performClick()

        assertEquals(1, submitted)
        assertEquals("토요일 성수 브런치", state.form.title)
    }

    @Test
    fun dateFieldOpensPickerAndCancelKeepsEmptyValue() {
        var state by mutableStateOf(AppointmentCreateUiState())
        compose.setContent {
            KkuTheme { AppointmentCreateScreen(state, today, { state = state.copy(form = it) }, {}, {}, {}, {}) }
        }

        compose.onNodeWithContentDescription("날짜 선택 안 함", substring = true).performClick()
        val picker = hasAnyAncestor(isDialog())
        compose.onNode(hasText("날짜 선택") and picker).assertIsDisplayed()
        compose.onNode(hasText("취소") and picker).performClick()

        assertEquals(null, state.form.date)
    }

    @Test
    fun scaleRequiredDialogOffersAssessment() {
        var assessed = 0
        var dismissed = 0
        compose.setContent {
            KkuTheme {
                AppointmentCreateScreen(
                    AppointmentCreateUiState(needsScale = true), today, {}, {}, {}, { assessed++ }, { dismissed++ },
                )
            }
        }

        compose.onNodeWithText("기준 착장 평가가 필요해요").assertIsDisplayed()
        compose.onNodeWithText("나중에").performClick()
        compose.onNodeWithText("평가하러 가기").performClick()

        assertEquals(1, dismissed)
        assertEquals(1, assessed)
    }
}
