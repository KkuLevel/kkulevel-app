package com.kkulevel.kkulevel.feature.mypage

import com.kkulevel.kkulevel.feature.friends.TestFriendRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MyFriendCodeViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `불러오기 전에는 로딩 중이고 코드가 없다`() {
        val state = MyFriendCodeViewModel(TestFriendRepository()).state.value

        assertTrue(state.loading)
        assertNull(state.code)
    }

    @Test
    fun `서버가 준 코드를 그대로 보인다`() {
        val vm = MyFriendCodeViewModel(TestFriendRepository())
        vm.load()

        assertFalse(vm.state.value.loading)
        assertEquals("KKUMEABC", vm.state.value.code)
    }

    @Test
    fun `실패하면 코드 없이 로딩만 끝나고 다시 불러오면 코드가 보인다`() {
        val repository = TestFriendRepository().apply { failCode = true }
        val vm = MyFriendCodeViewModel(repository)
        vm.load()

        assertFalse(vm.state.value.loading)
        assertNull(vm.state.value.code)

        repository.failCode = false
        vm.load()
        assertEquals("KKUMEABC", vm.state.value.code)
    }

    @Test
    fun `다시 불러오는 중에는 옛 응답이 늦게 와도 새 상태를 덮지 않는다`() {
        val gate = CompletableDeferred<Unit>()
        val repository = TestFriendRepository().apply {
            codeOverride = "OLDCODE1"
            codeGate = gate
        }
        val vm = MyFriendCodeViewModel(repository)
        vm.load()
        assertTrue(vm.state.value.loading)

        repository.codeOverride = "NEWCODE2"
        vm.load()
        gate.complete(Unit)

        assertFalse(vm.state.value.loading)
        assertEquals("NEWCODE2", vm.state.value.code)
    }
}
