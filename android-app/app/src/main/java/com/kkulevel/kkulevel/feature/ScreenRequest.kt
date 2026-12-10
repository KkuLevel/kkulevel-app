package com.kkulevel.kkulevel.feature

import com.kkulevel.kkulevel.core.network.KkuApiException
import com.kkulevel.kkulevel.core.network.kkuApiCall
import com.kkulevel.kkulevel.data.fake.FakeApiException

internal suspend fun screenRequest(action: suspend () -> Unit, onError: suspend (Exception) -> Unit) {
    try {
        kkuApiCall { action() }
    } catch (failure: KkuApiException) {
        onError(failure)
    } catch (failure: FakeApiException) {
        onError(failure)
    }
}

internal fun errorCode(failure: Exception): String? = when (failure) {
    is KkuApiException -> failure.code
    is FakeApiException -> failure.code
    else -> null
}

internal fun screenError(failure: Exception): String = when (errorCode(failure)) {
    "NETWORK_ERROR" -> "인터넷 연결을 확인해 주세요"
    "TIMEOUT" -> "요청 시간이 초과됐어요. 다시 시도해 주세요"
    "PHOTO_SLOT_FULL", "PHOTO_SLOT_TAKEN" -> "사진 칸이 이미 찼어요. 다른 칸을 선택해 주세요"
    "PHOTO_INVALID_FILE" -> "사진을 읽을 수 없어요. 다른 사진을 골라 주세요"
    "PHOTO_NOT_FOUND" -> "이미 삭제됐거나 찾을 수 없는 사진이에요"
    else -> "잠시 후 다시 시도해 주세요"
}
