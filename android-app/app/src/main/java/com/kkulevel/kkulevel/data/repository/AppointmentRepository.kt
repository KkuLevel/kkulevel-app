package com.kkulevel.kkulevel.data.repository

import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest

/** 약속 API. 실패하면 예외를 던져요. */
interface AppointmentRepository {
    /** `GET /appointments`. 참여 중인 약속을 시작 시각 순으로. 취소된 약속은 빠져요. */
    suspend fun getAppointments(): List<AppointmentSummary>

    /** `GET /appointments/{id}` */
    suspend fun getAppointment(id: Long): AppointmentDetail

    /** `POST /appointments`. 만든 사람도 참여자가 돼요. */
    suspend fun createAppointment(request: CreateAppointmentRequest): AppointmentDetail

    /** `PATCH /appointments/{id}`. 만든 사람만. */
    suspend fun updateAppointment(
        id: Long,
        request: UpdateAppointmentRequest,
    ): AppointmentDetail

    /** `POST /appointments/{id}/cancel`. 만든 사람만. */
    suspend fun cancelAppointment(id: Long)

    /** `GET /appointments/invites/{code}` */
    suspend fun getInvite(inviteCode: String): InvitePreview

    /** `POST /appointments/join`. 이미 참여 중이면 그대로 돌려줘요. */
    suspend fun joinAppointment(inviteCode: String): AppointmentDetail

    /** `POST /appointments/{id}/decline` */
    suspend fun declineAppointment(id: Long)

    /** `PUT /appointments/{id}/my-level`. 처음 제출과 수정이 같아요. */
    suspend fun submitMyLevel(
        id: Long,
        level: Int,
    ): AppointmentDetail

    /** `POST /appointments/{id}/close`. 만든 사람이 제출한 사람만으로 결과를 내요. */
    suspend fun closeAppointment(id: Long): AppointmentDetail

    /** `GET /appointments/{id}/result`. 내 결과만. */
    suspend fun getResult(id: Long): AppointmentResult
}
