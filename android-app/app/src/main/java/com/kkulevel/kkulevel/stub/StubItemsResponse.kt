// 임시: #190이 병합되면 지운다
package com.kkulevel.kkulevel.stub

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 목록 응답 `{"items": [...]}`의 껍데기예요. #190이 목록 처리를 정하면 서버 구현의 `.items` 꺼내기도 같이 고쳐요. */
@Serializable
data class StubItemsResponse<T>(
    @SerialName("items") val items: List<T>,
)
