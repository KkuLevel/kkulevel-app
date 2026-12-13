package com.kkulevel.kkulevel.feature.onboarding

import com.kkulevel.kkulevel.MainDispatcherRule
import org.junit.Rule
import com.kkulevel.kkulevel.feature.auth.ApiFailure
import com.kkulevel.kkulevel.feature.auth.FakeInvite
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

private class FakeData : OnboardingData {
    var fetchFailure: Exception? = null
    var submitFailure: Exception? = null
    var offset: Double? = -1.5
    var fetches = 0
    var submitted: Map<Long, Int>? = null

    override suspend fun fetchOutfits(): OutfitSet {
        fetches++
        fetchFailure?.let { throw it }
        return OutfitSet(
            // 순서를 섞어서 줘요
            outfits = listOf(3L, 1L, 2L).map { Outfit(it, "/o/$it", emptyList(), it.toInt()) },
            levelLabels = mapOf(1 to "서버 문구"),
        )
    }

    override suspend fun submitRatings(scores: Map<Long, Int>): Double? {
        submitFailure?.let { throw it }
        submitted = scores
        return offset
    }
}

class OnboardingTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val data = FakeData()
    private val store = OnboardingStore(data)

    private fun RateViewModel.rateAll() {
        listOf(1, 3, 5).forEach {
            select(it)
            next()
        }
    }

    @Test
    fun `02-0에서 불러온 목록을 02가 다시 부르지 않고 순서대로 씀`() {
        val intro = IntroViewModel(store)
        assertEquals(IntroUiState.Ready(3, listOf("/o/1", "/o/2", "/o/3")), intro.state.value)
        val rate = RateViewModel(store)
        assertEquals(1, data.fetches)
        assertEquals(listOf(1L, 2L, 3L), rate.state.value.outfits.map { it.id })
    }

    @Test
    fun `불러오기에 실패하면 다시 시도할 수 있음`() {
        data.fetchFailure = ApiFailure(ApiFailure.NETWORK)
        val intro = IntroViewModel(store)
        assertEquals(IntroUiState.Failed, intro.state.value)
        data.fetchFailure = null
        intro.retry()
        assertEquals(IntroUiState.Ready(3, listOf("/o/1", "/o/2", "/o/3")), intro.state.value)
    }

    @Test
    fun `점수를 고르기 전에는 다음으로 못 감`() {
        val rate = RateViewModel(store)
        rate.next()
        assertEquals(0, rate.state.value.index)
        rate.select(3)
        assertTrue(rate.state.value.canProceed)
    }

    @Test
    fun `뒤로 가도 고른 점수가 남고, 첫 착장에서는 화면을 닫게 함`() {
        val rate = RateViewModel(store)
        rate.select(2)
        rate.next()
        assertNull(rate.state.value.score)
        assertTrue(rate.back())
        assertEquals(2, rate.state.value.score)
        assertFalse(rate.back())
    }

    @Test
    fun `마지막에 전체를 한 번에 제출`() {
        val rate = RateViewModel(store)
        rate.rateAll()
        assertEquals(mapOf(1L to 1, 2L to 3, 3L to 5), data.submitted)
        assertTrue(rate.state.value.submitted)
        assertEquals(-1.5, store.meanOffset)
    }

    @Test
    fun `SCALE_NOT_FITTABLE이면 안내하고 02에 머묾`() {
        data.submitFailure = ApiFailure("SCALE_NOT_FITTABLE")
        val rate = RateViewModel(store)
        rate.rateAll()
        assertFalse(rate.state.value.submitted)
        assertFalse(rate.state.value.submitting)
        assertEquals(2, rate.state.value.index)
        assertTrue(rate.state.value.message!!.startsWith("이 점수로는"))
    }

    @Test
    fun `02-9는 요약과 초대 코드를 보여 주고, 코드는 누를 때 지움`() {
        RateViewModel(store).rateAll()
        val invite = FakeInvite("ABC123")
        val done = DoneViewModel(store, invite)
        assertEquals("평균 1.5점 낮게", done.summary?.valueText)
        assertEquals(RatedOutfit("/o/2", 3), done.ratedOutfits[1])
        assertEquals("ABC123", invite.code)
        assertEquals("ABC123", done.takeInviteCode())
        assertNull(invite.code)
    }

    @Test
    fun `계정이 바뀌면 요약을 지움`() {
        RateViewModel(store).rateAll()
        store.clear()
        assertTrue(store.ratedOutfits.isEmpty())
        assertNull(DoneViewModel(store, FakeInvite()).summary)
    }

    @Test
    fun `요약 문구와 막대 위치`() {
        assertEquals("비슷하게", ScaleSummary(0.2).valueText)
        assertEquals("평균 2점 높게", ScaleSummary(2.0).valueText)
        assertEquals("평균 0.3점 낮게", ScaleSummary(-0.25).valueText)
        assertEquals(-1f, ScaleSummary(-9.0).position)
    }
}
