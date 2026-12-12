package com.kkulevel.kkulevel.feature.appointment

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kkulevel.kkulevel.core.designsystem.KkuTheme
import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentParticipant
import com.kkulevel.kkulevel.data.model.AppointmentStatus
import java.time.LocalDate
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppointmentDetailScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    /** 내가 만들고 나·지훈·민지가 낸 약속 */
    private val mine = AppointmentDetail(
        id = 2, title = "동아리 회식", startsAt = OffsetDateTime.parse("2026-12-17T19:00+09:00"),
        place = "흑석역 근처", status = AppointmentStatus.COLLECTING, inviteCode = "DNG24H", createdByMe = true,
        myLevel = 5, submittedCount = 3, participantCount = 4,
        participants = listOf(
            AppointmentParticipant(isMe = true, isCreator = true, submitted = true),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "지훈"),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = true, nickname = "민지"),
            AppointmentParticipant(isMe = false, isCreator = false, submitted = false, nickname = "서연"),
        ),
    )

    /** 민지가 만들고 민지만 낸 약속 */
    private val others = mine.copy(
        createdByMe = false, myLevel = null, submittedCount = 1, participantCount = 2,
        participants = listOf(
            AppointmentParticipant(isMe = false, isCreator = true, submitted = true, nickname = "민지"),
            AppointmentParticipant(isMe = true, isCreator = false, submitted = false),
        ),
    )

    // 화면이 한 화면에 다 들어오면 스크롤 semantics가 없어서 performScrollTo가 실패해요. 스크롤이 있을 때만 움직여요
    private fun SemanticsNodeInteraction.scrollIfScrollable(): SemanticsNodeInteraction {
        var parent: SemanticsNode? = fetchSemanticsNode().parent
        while (parent != null && SemanticsActions.ScrollBy !in parent.config) parent = parent.parent
        return if (parent != null) performScrollTo() else this
    }

    private fun show(state: AppointmentDetailUiState) = compose.setContent {
        KkuTheme {
            AppointmentDetailScreen(
                state = state,
                today = LocalDate.of(2026, 12, 12),
                onBack = { events += "back" },
                onRetry = { events += "retry" },
                onRefresh = { events += "refresh" },
                onStartEdit = { events += "edit" },
                onEditChange = { events += "change:${it.title}" },
                onDismissEdit = { events += "dismiss" },
                onSaveEdit = { events += "save" },
                onCopyCode = { events += "copy:$it" },
                onShare = { events += "share:$it" },
                onOpenLevel = { events += "level" },
                onOpenResult = { events += "result" },
                onHome = { events += "home" },
                onConfirmClose = { events += "close" },
                onConfirmCancel = { events += "cancel" },
            )
        }
    }

    @Test
    fun creatorSeesEditCancelAndOnlyMyLevel() {
        show(AppointmentDetailUiState(appointment = mine, loading = false))

        compose.onNodeWithText("동아리 회식").assertIsDisplayed()
        compose.onNodeWithText("흑석역 근처").assertIsDisplayed()
        compose.onNodeWithText("3/4 입력 완료").assertIsDisplayed()
        compose.onNodeWithContentDescription("나 (만든 사람) 완료 · Lv 5").assertIsDisplayed()
        compose.onNodeWithContentDescription("지훈 완료").assertIsDisplayed()
        compose.onNodeWithContentDescription("서연 대기").assertIsDisplayed()
        compose.onNodeWithText("수정").performClick()
        compose.onNodeWithText("약속 취소").scrollIfScrollable().assertIsDisplayed()

        assertEquals(listOf("edit"), events)
    }

    @Test
    fun otherParticipantHasNoEditCancelOrClose() {
        show(AppointmentDetailUiState(appointment = others, loading = false))

        compose.onNodeWithText("수정").assertDoesNotExist()
        compose.onNodeWithText("약속 취소").assertDoesNotExist()
        compose.onNodeWithText("지금 결과 보기").assertDoesNotExist()
        compose.onNodeWithContentDescription("민지 완료").assertIsDisplayed()
        compose.onNodeWithText("레벨 입력하기").performClick()

        assertEquals(listOf("level"), events)
    }

    @Test
    fun closeAsksFirstThenCloses() {
        show(AppointmentDetailUiState(appointment = mine, loading = false))

        compose.onNodeWithText("지금 결과 보기").scrollIfScrollable().performClick()
        compose.onNodeWithText("지금 결과를 낼까요?").assertIsDisplayed()
        compose.onNodeWithText("아직 입력하지 않은 1명은 결과 레벨 없이 끝나요. 이후에는 레벨을 고칠 수 없어요.").assertIsDisplayed()
        compose.onNodeWithText("결과 내기").performClick()

        assertEquals(listOf("close"), events)
    }

    @Test
    fun cancelAsksFirstAndCanBeDismissed() {
        show(AppointmentDetailUiState(appointment = mine, loading = false))

        compose.onNodeWithText("약속 취소").scrollIfScrollable().performClick()
        compose.onNodeWithText("그만두기").performClick()
        assertEquals(emptyList<String>(), events)

        compose.onNodeWithText("약속 취소").scrollIfScrollable().performClick()
        compose.onNode(hasText("약속 취소") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun inviteCodeCopiesAndSharesTextWithCode() {
        show(AppointmentDetailUiState(appointment = mine, loading = false))

        compose.onNodeWithText("DNG24H").assertIsDisplayed()
        compose.onNodeWithText("복사").performClick()
        compose.onNodeWithText("공유").performClick()

        assertEquals("copy:DNG24H", events[0])
        assertTrue(events[1].startsWith("share:[꾸레벨] '동아리 회식' 약속에 초대해요"))
        assertTrue(events[1].contains("초대 코드: DNG24H"))
    }

    @Test
    fun resultedHasNoInviteAndOpensResult() {
        show(AppointmentDetailUiState(appointment = mine.copy(status = AppointmentStatus.RESULTED), loading = false))

        compose.onNodeWithText("DNG24H").assertDoesNotExist()
        compose.onNodeWithText("결과가 나온 약속이에요").assertIsDisplayed()
        compose.onNodeWithText("결과 보기").performClick()

        assertEquals(listOf("result"), events)
    }

    @Test
    fun editSheetShowsErrorAndDisablesUnchangedSave() {
        val form = AppointmentFormValue.of(mine.title, mine.startsAt, mine.place, java.time.ZoneId.of("Asia/Seoul"))
        show(
            AppointmentDetailUiState(
                appointment = mine, loading = false, editForm = form, editOriginal = form,
                editError = "인터넷 연결을 확인해 주세요",
            ),
        )

        compose.onNodeWithText("약속 수정").assertIsDisplayed()
        compose.onNodeWithText("인터넷 연결을 확인해 주세요").assertIsDisplayed()
        compose.onNodeWithText("저장").assertIsNotEnabled()
    }

    @Test
    fun loadErrorRetries() {
        show(AppointmentDetailUiState(loading = false, loadError = "인터넷 연결을 확인해 주세요"))

        compose.onNodeWithText("다시 불러오기").performClick()

        assertEquals(listOf("retry"), events)
    }
}
