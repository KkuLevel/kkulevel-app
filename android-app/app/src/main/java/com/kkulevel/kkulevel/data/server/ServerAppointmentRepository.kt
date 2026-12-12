package com.kkulevel.kkulevel.data.server

import com.kkulevel.kkulevel.data.model.AppointmentDetail
import com.kkulevel.kkulevel.data.model.AppointmentResult
import com.kkulevel.kkulevel.data.model.AppointmentSummary
import com.kkulevel.kkulevel.data.model.CreateAppointmentRequest
import com.kkulevel.kkulevel.data.model.InvitePreview
import com.kkulevel.kkulevel.data.model.JoinAppointmentRequest
import com.kkulevel.kkulevel.data.model.SubmitLevelRequest
import com.kkulevel.kkulevel.data.model.UpdateAppointmentRequest
import com.kkulevel.kkulevel.data.remote.AppointmentApi
import com.kkulevel.kkulevel.data.remote.retryOnNetworkError
import com.kkulevel.kkulevel.data.repository.AppointmentRepository
import kotlinx.coroutines.delay

/**
 * 서버 약속 API예요. 목록·상세·결과 조회만 네트워크 오류에 다시 시도해요 (Flutter에서 `retryOnlyNetworkErrors`를 붙인 세 곳).
 * 만들기·수정·제출 같은 변경은 다시 보내면 두 번 반영될 수 있어서 다시 시도하지 않아요.
 */
class ServerAppointmentRepository(
    private val api: AppointmentApi,
    private val retryWait: suspend (Long) -> Unit = { delay(it) },
) : AppointmentRepository {
    override suspend fun getAppointments(): List<AppointmentSummary> = retryOnNetworkError(retryWait) { api.list().items }

    override suspend fun getAppointment(id: Long): AppointmentDetail = retryOnNetworkError(retryWait) { api.get(id) }

    override suspend fun createAppointment(request: CreateAppointmentRequest): AppointmentDetail = api.create(request)

    override suspend fun updateAppointment(
        id: Long,
        request: UpdateAppointmentRequest,
    ): AppointmentDetail = api.update(id, request)

    override suspend fun cancelAppointment(id: Long) = api.cancel(id)

    override suspend fun getInvite(inviteCode: String): InvitePreview = api.getInvite(inviteCode)

    override suspend fun joinAppointment(inviteCode: String): AppointmentDetail = api.join(JoinAppointmentRequest(inviteCode))

    override suspend fun declineAppointment(id: Long) = api.decline(id)

    override suspend fun submitMyLevel(
        id: Long,
        level: Int,
    ): AppointmentDetail = api.submitLevel(id, SubmitLevelRequest(level))

    override suspend fun closeAppointment(id: Long): AppointmentDetail = api.close(id)

    override suspend fun getResult(id: Long): AppointmentResult = retryOnNetworkError(retryWait) { api.getResult(id) }
}
