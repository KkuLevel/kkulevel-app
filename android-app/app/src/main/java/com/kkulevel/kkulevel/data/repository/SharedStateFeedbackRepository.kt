package com.kkulevel.kkulevel.data.repository

import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.PendingFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 대기 중인 피드백 목록을 들고 있고, 제출한 뒤 다시 불러오는 규칙을 한 곳에 둔 기본 클래스예요.
 * 가짜와 서버 구현이 이 클래스를 상속해서 서버를 부르는 부분만 채워요.
 *
 * 불러오기와 제출(+다시 불러오기)은 하나씩 차례로 해요. 제출 전에 시작한 불러오기의 오래된 응답이
 * 제출한 약속을 되살리지 않게 하려는 거예요.
 *
 * 계정이 바뀌면 세대 번호를 올려요. 이전 세대에서 시작한 응답은 상태에 넣지 않고, 비우기는 잠금을 기다리지 않아요.
 */
abstract class SharedStateFeedbackRepository : FeedbackRepository {
    private val state = MutableStateFlow<List<PendingFeedback>?>(null)
    override val pending: StateFlow<List<PendingFeedback>?> = state.asStateFlow()
    private val stateLock = Any()

    /** 계정마다 따로 갖는 잠금이에요. 비우면 새 것으로 바뀌어서 새 계정은 멈춘 이전 요청을 기다리지 않아요 */
    private class Generation {
        val mutex = Mutex()
    }

    @Volatile
    private var generation = Generation()

    override suspend fun clearAccountState() {
        synchronized(stateLock) {
            generation = Generation()
            resetAccountData()
            state.value = null
        }
    }

    /** 시작할 때 본 세대 그대로일 때만 상태를 바꿔요 */
    private fun applyIfCurrent(
        startedGeneration: Generation,
        block: () -> Unit,
    ) {
        synchronized(stateLock) {
            if (generation === startedGeneration) block()
        }
    }

    protected open fun resetAccountData() = Unit

    protected abstract suspend fun fetchPending(): List<PendingFeedback>

    protected abstract suspend fun submitFeedback(
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse

    override suspend fun refreshPending(): List<PendingFeedback> {
        val started = generation
        return started.mutex.withLock { load(started) }
    }

    override suspend fun submit(
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse {
        val started = generation
        return started.mutex.withLock {
            val response = submitFeedback(appointmentId, answer)
            // 다시 불러오기 전에도 제출한 약속은 바로 빠져요
            applyIfCurrent(started) {
                state.update { list -> list?.filterNot { it.appointmentId == appointmentId } }
            }
            // 제출은 이미 서버에 반영됐어요. 화면을 떠나 취소돼도 끝까지 불러오고, 실패해도 제출을 실패로 알리지 않아요
            withContext(NonCancellable) {
                try {
                    if (generation === started) load(started)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            response
        }
    }

    /** 잠금 안에서만 불러요 */
    private suspend fun load(startedGeneration: Generation): List<PendingFeedback> =
        fetchPending().also { applyIfCurrent(startedGeneration) { state.value = it } }
}
