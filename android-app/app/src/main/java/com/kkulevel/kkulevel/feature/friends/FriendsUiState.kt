package com.kkulevel.kkulevel.feature.friends

import com.kkulevel.kkulevel.feature.friends.data.Friend
import com.kkulevel.kkulevel.feature.friends.data.FriendRequest

/** 친구 추가 창에 보여 줄 오류 */
enum class AddFriendError { NotFound, Self, AlreadyFriend, RequestExists, Network }

/** 친구 추가가 끝난 뒤 스낵바로 알릴 내용 */
enum class AddFriendNotice {
    /** 요청을 보냈어요. 상대가 수락하면 목록에 보여요 */
    Requested,

    /** 상대가 먼저 보낸 요청이 있어서 바로 친구가 됐어요 */
    BecameFriends,
}

data class AddFriendDialogState(
    val code: String = "",
    val error: AddFriendError? = null,
    val isSubmitting: Boolean = false,
)

/** 삭제·차단 확인 창이 묻는 대상 */
sealed interface FriendConfirm {
    val friend: Friend

    data class Delete(override val friend: Friend) : FriendConfirm

    data class Block(override val friend: Friend) : FriendConfirm
}

data class FriendsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val friends: List<Friend> = emptyList(),
    val requests: List<FriendRequest> = emptyList(),
    val query: String = "",
    val myFriendCode: String = "",
    val addDialog: AddFriendDialogState? = null,
    val addNotice: AddFriendNotice? = null,
    val confirm: FriendConfirm? = null,
    val actionFailed: Boolean = false,
    /** 바꾸기는 됐는데 목록을 다시 받지 못했어요 */
    val refreshFailed: Boolean = false,
    /** 수락·거절을 보내는 중인 요청. 버튼을 막는 데 써요 */
    val pendingRequestIds: Set<Long> = emptySet(),
) {
    private val keyword get() = query.trim()

    /** 닉네임으로 거른 목록. 서버 응답에 친구 코드가 없어서 코드로는 거르지 않아요 */
    val visibleFriends: List<Friend>
        get() = friends.filter { it.nickname.contains(keyword, ignoreCase = true) }

    val visibleRequests: List<FriendRequest>
        get() = requests.filter { it.nickname.contains(keyword, ignoreCase = true) }

    val isSearching: Boolean get() = keyword.isNotEmpty()
}
