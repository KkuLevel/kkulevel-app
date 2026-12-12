package com.kkulevel.kkulevel.feature.friends.data

import com.kkulevel.kkulevel.core.network.ApiItems
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** 서버 `FriendController`와 경로·메서드가 같아요 */
interface FriendApi {
    @GET("friends")
    suspend fun friends(): FriendsResponse

    @GET("friends/requests")
    suspend fun requests(): FriendRequestsResponse

    @GET("friends/requests/sent")
    suspend fun sentRequests(): ApiItems<SentFriendRequest>

    @GET("friends/blocks")
    suspend fun blocks(): ApiItems<BlockedUser>

    @GET("users/me/friend-code")
    suspend fun myFriendCode(): FriendCodeResponse

    @POST("friends")
    suspend fun add(
        @Body request: AddFriendRequest,
    ): AddFriendResponse

    @POST("friends/requests/{id}/accept")
    suspend fun accept(
        @Path("id") requestId: Long,
    )

    @POST("friends/requests/{id}/decline")
    suspend fun decline(
        @Path("id") requestId: Long,
    )

    @DELETE("friends/{userId}")
    suspend fun delete(
        @Path("userId") userId: Long,
    )

    @POST("friends/{userId}/block")
    suspend fun block(
        @Path("userId") userId: Long,
    )

    @DELETE("friends/requests/{id}")
    suspend fun cancel(
        @Path("id") requestId: Long,
    )

    @DELETE("friends/{userId}/block")
    suspend fun unblock(
        @Path("userId") userId: Long,
    )
}
