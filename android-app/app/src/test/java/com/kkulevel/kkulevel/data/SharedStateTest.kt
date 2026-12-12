package com.kkulevel.kkulevel.data

import com.kkulevel.kkulevel.data.model.AppointmentStatus
import com.kkulevel.kkulevel.data.model.FeedbackAnswer
import com.kkulevel.kkulevel.data.model.FeedbackResponse
import com.kkulevel.kkulevel.data.model.LevelPhoto
import com.kkulevel.kkulevel.data.model.PendingFeedback
import com.kkulevel.kkulevel.data.model.PhotoFile
import com.kkulevel.kkulevel.data.repository.SharedStateFeedbackRepository
import com.kkulevel.kkulevel.data.repository.SharedStatePhotoRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

private val At = OffsetDateTime.parse("2026-12-01T12:00:00+09:00")

private fun pendingItem(id: Long) = PendingFeedback(id, "약속 $id", At, AppointmentStatus.RESULTED, 3, emptyList())

private fun photo(
    id: Long,
    level: Int,
    slot: Int,
) = LevelPhoto(id, level, slot, "/photos/$id/image", "/photos/$id/thumb", At)

/** 서버 목록을 흉내 내고 불러온 횟수를 세는 테스트용 구현 */
private class CountingFeedbackRepository(
    val server: MutableList<PendingFeedback>,
) : SharedStateFeedbackRepository() {
    var fetchCalls = 0

    /** 설정하면 불러오기가 서버 목록을 읽은 뒤 이 신호를 기다려요 */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun fetchPending(): List<PendingFeedback> {
        fetchCalls++
        val snapshot = server.toList()
        gate?.await()
        return snapshot
    }

    override suspend fun submitFeedback(
        appointmentId: Long,
        answer: FeedbackAnswer,
    ): FeedbackResponse {
        server.removeAll { it.appointmentId == appointmentId }
        return FeedbackResponse(appointmentId, answer, At)
    }
}

private class InMemoryPhotoRepository(
    val server: MutableList<LevelPhoto>,
) : SharedStatePhotoRepository() {
    var failFetch = false
    var gate: CompletableDeferred<Unit>? = null
    private var nextId = 1000L

    override suspend fun fetchPhotos(level: Int?): List<LevelPhoto> {
        if (failFetch) error("network")
        val snapshot = server.filter { level == null || it.level == level }
        gate?.await()
        return snapshot
    }

    override suspend fun uploadPhoto(
        level: Int,
        file: PhotoFile,
        slot: Int?,
    ): LevelPhoto {
        val used = server.filter { it.level == level }.map { it.slot }
        return photo(nextId++, level, slot ?: (1..3).first { it !in used }).also { server += it }
    }

    override suspend fun movePhoto(
        id: Long,
        level: Int?,
        slot: Int?,
    ): LevelPhoto {
        val current = server.first { it.id == id }
        return current.copy(level = level ?: current.level, slot = slot ?: 1).also { server[server.indexOf(current)] = it }
    }

    override suspend fun replacePhotoFile(
        id: Long,
        file: PhotoFile,
    ): LevelPhoto = server.first { it.id == id }

    override suspend fun deletePhoto(id: Long) {
        server.removeAll { it.id == id }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SharedStateTest {
    @Test
    fun 제출하면_대기_목록을_서버에서_다시_불러온다() = runTest {
        val repo = CountingFeedbackRepository(mutableListOf(pendingItem(1), pendingItem(2)))
        repo.refreshPending()
        assertEquals(1, repo.fetchCalls)
        // 제출하는 사이 서버에 새 항목이 생겼다고 해요. 다시 불러와야만 상태에 보여요
        repo.server += pendingItem(3)

        repo.submit(1, FeedbackAnswer.MORE)

        assertEquals(2, repo.fetchCalls)
        assertEquals(listOf(2L, 3L), repo.pending.value!!.map { it.appointmentId })
    }

    @Test
    fun 제출_전에_시작한_불러오기가_늦게_끝나도_제출한_약속이_되살아나지_않는다() = runTest {
        val repo = CountingFeedbackRepository(mutableListOf(pendingItem(1), pendingItem(2)))
        repo.gate = CompletableDeferred()
        val refresh = launch { repo.refreshPending() }
        runCurrent()
        val submit = launch { repo.submit(1, FeedbackAnswer.LESS) }
        runCurrent()

        repo.gate!!.complete(Unit)
        refresh.join()
        submit.join()

        assertEquals(listOf(2L), repo.pending.value!!.map { it.appointmentId })
    }

    @Test
    fun 사진을_연달아_지울_때_먼저_시작한_불러오기가_늦어도_지운_사진이_돌아오지_않는다() = runTest {
        val repo = InMemoryPhotoRepository(mutableListOf(photo(1, 3, 1), photo(2, 3, 2), photo(3, 3, 3)))
        repo.refresh(3)
        repo.gate = CompletableDeferred()
        val first = launch { repo.delete(1) }
        runCurrent()
        val second = launch { repo.delete(2) }
        runCurrent()

        repo.gate!!.complete(Unit)
        first.join()
        second.join()

        assertEquals(listOf(3L), repo.photosByLevel.value.getValue(3).map { it.id })
    }

    @Test
    fun 다시_불러오기가_실패해도_변경_결과는_상태에_남는다() = runTest {
        val repo = InMemoryPhotoRepository(mutableListOf(photo(1, 3, 1), photo(2, 3, 2)))
        repo.refresh(3)
        repo.failFetch = true

        val uploaded = repo.upload(3, PhotoFile(byteArrayOf(1)))
        assertEquals(listOf(1L, 2L, uploaded.id), repo.photosByLevel.value.getValue(3).map { it.id })

        repo.delete(1)
        assertTrue(repo.photosByLevel.value.getValue(3).none { it.id == 1L })
    }

    @Test
    fun 범위_밖_레벨을_불러오면_키가_생기지_않는다() = runTest {
        val repo = InMemoryPhotoRepository(mutableListOf())
        try {
            repo.refresh(9)
            org.junit.Assert.fail()
        } catch (_: IllegalArgumentException) {
        }
        assertTrue(repo.photosByLevel.value.isEmpty())
    }

    @Test
    fun 멈춘_불러오기가_있어도_계정_상태_비우기는_바로_끝나고_늦은_응답은_반영되지_않는다() = runTest {
        val repo = CountingFeedbackRepository(mutableListOf(pendingItem(1)))
        repo.gate = CompletableDeferred()
        val refresh = launch { repo.refreshPending() }
        runCurrent()

        repo.clearAccountState()

        assertEquals(null, repo.pending.value)
        repo.gate!!.complete(Unit)
        refresh.join()
        assertEquals(null, repo.pending.value)
    }

    @Test
    fun 비운_뒤_새로_시작한_불러오기는_정상으로_반영된다() = runTest {
        val repo = CountingFeedbackRepository(mutableListOf(pendingItem(1)))
        repo.clearAccountState()

        repo.refreshPending()

        assertEquals(listOf(1L), repo.pending.value!!.map { it.appointmentId })
    }

    @Test
    fun 비운_직후_새_불러오기는_멈춘_이전_요청을_기다리지_않는다() = runTest {
        val repo = CountingFeedbackRepository(mutableListOf(pendingItem(1)))
        val oldGate = CompletableDeferred<Unit>()
        repo.gate = oldGate
        val old = launch { repo.refreshPending() }
        runCurrent()

        repo.clearAccountState()
        repo.gate = null
        // 이전 요청이 아직 멈춰 있어도 끝나야 해요
        repo.refreshPending()

        assertEquals(listOf(1L), repo.pending.value!!.map { it.appointmentId })
        assertTrue(old.isActive)
        oldGate.complete(Unit)
        old.join()
        assertEquals(listOf(1L), repo.pending.value!!.map { it.appointmentId })
    }

    @Test
    fun 사진도_멈춘_불러오기가_있어도_비우기가_바로_끝나고_늦은_응답은_반영되지_않는다() = runTest {
        val repo = InMemoryPhotoRepository(mutableListOf(photo(1, 3, 1)))
        repo.gate = CompletableDeferred()
        val refresh = launch { repo.refresh(3) }
        runCurrent()

        repo.clearAccountState()

        assertTrue(repo.photosByLevel.value.isEmpty())
        repo.gate!!.complete(Unit)
        refresh.join()
        assertTrue(repo.photosByLevel.value.isEmpty())

        repo.gate = null
        repo.refresh(3)
        assertEquals(listOf(1L), repo.photosByLevel.value.getValue(3).map { it.id })
    }

    @Test
    fun 사진_변경_중에_비워도_이전_계정_결과가_상태에_남지_않는다() = runTest {
        val repo = InMemoryPhotoRepository(mutableListOf(photo(1, 3, 1), photo(2, 3, 2)))
        repo.refresh(3)
        repo.gate = CompletableDeferred()
        val delete = launch { repo.delete(1) }
        runCurrent()

        repo.clearAccountState()
        repo.gate!!.complete(Unit)
        delete.join()

        assertTrue(repo.photosByLevel.value.isEmpty())
    }
}
