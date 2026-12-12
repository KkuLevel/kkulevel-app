package com.kkulevel.kkulevel.feature.mypage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkulevel.kkulevel.feature.friends.data.FriendRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 08-A 친구 코드 카드의 상태예요. 실패하면 [code]가 null인 채로 로딩이 끝나고, 카드는 숨겨요 */
data class MyFriendCodeState(
    val loading: Boolean = true,
    val code: String? = null,
)

@HiltViewModel
class MyFriendCodeViewModel
    @Inject
    constructor(
        private val repository: FriendRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow(MyFriendCodeState())
        val state: StateFlow<MyFriendCodeState> = _state.asStateFlow()

        private var job: Job? = null

        /** 화면에 들어올 때와 다시 시도할 때 불러요. 이전 요청은 취소해서 늦은 옛 응답이 새 상태를 덮지 않아요 */
        fun load() {
            job?.cancel()
            _state.value = MyFriendCodeState(loading = true)
            job = viewModelScope.launch {
                _state.value = try {
                    MyFriendCodeState(loading = false, code = repository.getMyFriendCode().friendCode)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    MyFriendCodeState(loading = false)
                }
            }
        }
    }
