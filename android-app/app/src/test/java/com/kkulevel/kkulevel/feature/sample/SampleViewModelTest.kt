package com.kkulevel.kkulevel.feature.sample

import org.junit.Assert.assertEquals
import org.junit.Test

class SampleViewModelTest {
    @Test
    fun `처음 상태는 0이다`() {
        val viewModel = SampleViewModel()

        assertEquals(SampleUiState(count = 0), viewModel.uiState.value)
    }

    @Test
    fun `onIncrement를 부르면 count가 1 늘어난다`() {
        val viewModel = SampleViewModel()

        viewModel.onIncrement()
        viewModel.onIncrement()

        assertEquals(2, viewModel.uiState.value.count)
    }
}
