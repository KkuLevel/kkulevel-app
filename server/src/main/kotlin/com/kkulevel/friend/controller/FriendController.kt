package com.kkulevel.friend.controller

import com.kkulevel.common.auth.LoginUser
import com.kkulevel.common.dto.ItemsResponse
import com.kkulevel.friend.domain.FriendshipStatus
import com.kkulevel.friend.dto.AddFriendRequest
import com.kkulevel.friend.dto.AddFriendResponse
import com.kkulevel.friend.dto.BlockedUserResponse
import com.kkulevel.friend.dto.FriendCodeResponse
import com.kkulevel.friend.dto.FriendRequestResponse
import com.kkulevel.friend.dto.FriendResponse
import com.kkulevel.friend.dto.SentFriendRequestResponse
import com.kkulevel.friend.service.FriendService
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 친구 (09 친구 목록·추가). */
@RestController
class FriendController(
    private val friendService: FriendService,
) {
    @Operation(summary = "내 친구 코드", description = "처음 조회할 때 8자리 코드를 만들어요. 그 뒤로는 같은 코드예요.")
    @GetMapping("/users/me/friend-code")
    fun getMyFriendCode(
        @LoginUser userId: Long,
    ): FriendCodeResponse = FriendCodeResponse(friendService.getMyFriendCode(userId))

    @Operation(
        summary = "친구 코드로 요청 보내기",
        description =
            "요청을 보내면 201과 pending이에요. 상대가 수락해야 친구 목록에 보여요. " +
                "pending일 때만 받는 사람에게 친구 요청 알림(friend_request)을 남기고 푸시를 보내요. " +
                "상대가 먼저 보낸 요청이 있으면 그 요청을 수락해서 200과 accepted예요. " +
                "없는 코드이거나 상대가 나를 차단했으면 404 FRIEND_CODE_NOT_FOUND, 내 코드면 400 CANNOT_ADD_SELF, " +
                "이미 친구면 409 ALREADY_FRIEND, 이미 보낸 요청이 있으면 409 FRIEND_REQUEST_EXISTS예요.",
    )
    @PostMapping("/friends")
    fun request(
        @LoginUser userId: Long,
        @Valid @RequestBody request: AddFriendRequest,
    ): ResponseEntity<AddFriendResponse> {
        val result = friendService.request(userId, request.friendCode)
        val status = if (result.status == FriendshipStatus.ACCEPTED) HttpStatus.OK else HttpStatus.CREATED
        return ResponseEntity.status(status).body(result)
    }

    @Operation(summary = "친구 목록", description = "서로 친구인 사람을 닉네임 순으로. 함께한 약속 수가 있어요. 탈퇴한 사람은 빠져요.")
    @GetMapping("/friends")
    fun getFriends(
        @LoginUser userId: Long,
    ): ItemsResponse<FriendResponse> = ItemsResponse(friendService.getFriends(userId))

    @Operation(
        summary = "받은 친구 요청",
        description = "아직 답하지 않은 받은 요청을 최근 순으로. 보낸 요청은 GET /friends/requests/sent에 있어요.",
    )
    @GetMapping("/friends/requests")
    fun getRequests(
        @LoginUser userId: Long,
    ): ItemsResponse<FriendRequestResponse> = ItemsResponse(friendService.getReceivedRequests(userId))

    @Operation(
        summary = "보낸 친구 요청",
        description = "내가 보내고 상대가 아직 답하지 않은 요청을 최근 순으로. user_id와 nickname은 받는 사람이에요. 받는 사람이 탈퇴했으면 빠져요.",
    )
    @GetMapping("/friends/requests/sent")
    fun getSentRequests(
        @LoginUser userId: Long,
    ): ItemsResponse<SentFriendRequestResponse> = ItemsResponse(friendService.getSentRequests(userId))

    @Operation(
        summary = "보낸 친구 요청 취소",
        description =
            "요청을 보낸 사람만. 요청이 지워져서 받은 사람의 목록에서도 사라지고, 다시 요청할 수 있어요. " +
                "없거나 내가 보낸 요청이 아니거나 이미 처리된 요청이면 404 FRIEND_REQUEST_NOT_FOUND예요.",
    )
    @DeleteMapping("/friends/requests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = friendService.cancel(userId, id)

    @Operation(summary = "친구 요청 수락", description = "요청을 받은 사람만. 아니거나 이미 처리한 요청이면 404 FRIEND_REQUEST_NOT_FOUND예요.")
    @PostMapping("/friends/requests/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun accept(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = friendService.accept(userId, id)

    @Operation(
        summary = "친구 요청 거절",
        description = "요청을 받은 사람만. 요청이 지워져서 상대는 다시 요청할 수 있어요. 아니면 404 FRIEND_REQUEST_NOT_FOUND예요.",
    )
    @PostMapping("/friends/requests/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun decline(
        @LoginUser userId: Long,
        @PathVariable id: Long,
    ) = friendService.decline(userId, id)

    @Operation(summary = "친구 삭제", description = "두 사람의 목록에서 모두 사라져요. 친구가 아니면 404 FRIEND_NOT_FOUND예요.")
    @DeleteMapping("/friends/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @LoginUser me: Long,
        @PathVariable userId: Long,
    ) = friendService.delete(me, userId)

    @Operation(
        summary = "차단",
        description =
            "친구 관계나 둘 사이의 요청(어느 방향이든)을 지우고, 상대가 내 코드로 요청하면 없는 코드처럼 404를 받게 해요. " +
                "친구도 요청 중도 아니면 404 FRIEND_NOT_FOUND, 나 자신이면 400 INVALID_REQUEST예요. " +
                "이미 차단했으면 그대로 204예요.",
    )
    @PostMapping("/friends/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun block(
        @LoginUser me: Long,
        @PathVariable userId: Long,
    ) = friendService.block(me, userId)

    @Operation(summary = "차단 목록", description = "내가 차단한 사람을 최근에 차단한 순으로. 나를 차단한 사람과 탈퇴한 사람은 빠져요.")
    @GetMapping("/friends/blocks")
    fun getBlocks(
        @LoginUser userId: Long,
    ): ItemsResponse<BlockedUserResponse> = ItemsResponse(friendService.getBlockedUsers(userId))

    @Operation(
        summary = "차단 해제",
        description =
            "내가 건 차단만 풀어요. 친구 관계는 돌아오지 않고, 두 사람 모두 친구 코드로 다시 요청할 수 있어요. " +
                "내가 차단하지 않은 상대(나를 차단한 상대 포함)면 404 FRIEND_NOT_FOUND예요.",
    )
    @DeleteMapping("/friends/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun unblock(
        @LoginUser me: Long,
        @PathVariable userId: Long,
    ) = friendService.unblock(me, userId)
}
