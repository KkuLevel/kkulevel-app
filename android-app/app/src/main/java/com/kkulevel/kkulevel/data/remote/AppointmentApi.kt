package com.kkulevel.kkulevel.data.remote

import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.JoinAppointmentRequest
import com.kkulevel.kkulevel.data.model.SubmitLevelRequest
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.stub.StubItemsResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** 서버 `AppointmentController`와 경로·메서드가 같아요 */
interface AppointmentApi {
    @GET("appointments")
    suspend fun list(): StubItemsResponse<AppointmentSummary>

    @GET("appointments/{id}")
    suspend fun get(
        @Path("id") id: Long,
    ): AppointmentDetail

    @POST("appointments")
    suspend fun create(
        @Body request: CreateAppointmentRequest,
    ): AppointmentDetail

    @PATCH("appointments/{id}")
    suspend fun update(
        @Path("id") id: Long,
        @Body request: UpdateAppointmentRequest,
    ): AppointmentDetail

    @POST("appointments/{id}/cancel")
    suspend fun cancel(
        @Path("id") id: Long,
    )

    @GET("appointments/invites/{code}")
    suspend fun getInvite(
        @Path("code") code: String,
    ): InvitePreview

    @POST("appointments/join")
    suspend fun join(
        @Body request: JoinAppointmentRequest,
    ): AppointmentDetail

    @POST("appointments/{id}/decline")
    suspend fun decline(
        @Path("id") id: Long,
    )

    @PUT("appointments/{id}/my-level")
    suspend fun submitLevel(
        @Path("id") id: Long,
        @Body request: SubmitLevelRequest,
    ): AppointmentDetail

    @POST("appointments/{id}/close")
    suspend fun close(
        @Path("id") id: Long,
    ): AppointmentDetail

    @GET("appointments/{id}/result")
    suspend fun getResult(
        @Path("id") id: Long,
    ): AppointmentResult
}
