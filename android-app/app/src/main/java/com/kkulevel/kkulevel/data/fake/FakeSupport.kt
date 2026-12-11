package com.kkulevel.kkulevel.data.fake

import kotlinx.coroutines.delay
import java.time.Clock
import java.time.ZoneId

/** 가짜 저장소가 던지는 오류. 서버의 상태 코드와 에러 코드를 따라 해요. 공통 오류 타입이 생기면 그걸로 바꿔요. */
class FakeApiException(
    val statusCode: Int,
    val code: String,
) : RuntimeException("$statusCode $code")

internal val SeoulZone: ZoneId = ZoneId.of("Asia/Seoul")

internal fun seoulClock(): Clock = Clock.system(SeoulZone)

/** 서버를 기다리는 느낌을 낼 때 써요. 테스트는 0이에요. */
internal suspend fun fakeLatency(millis: Long) {
    if (millis > 0) delay(millis)
}

/** 가짜 데이터의 로그인 사용자 id */
internal const val FAKE_ME = 1L
