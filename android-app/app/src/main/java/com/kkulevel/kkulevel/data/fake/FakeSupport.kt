package com.kkulevel.kkulevel.data.fake

import kotlinx.coroutines.delay
import java.time.Clock
import java.time.ZoneId

internal val SeoulZone: ZoneId = ZoneId.of("Asia/Seoul")

internal fun seoulClock(): Clock = Clock.system(SeoulZone)

/** 서버를 기다리는 느낌을 낼 때 써요. 테스트는 0이에요. */
internal suspend fun fakeLatency(millis: Long) {
    if (millis > 0) delay(millis)
}

/** 가짜 데이터의 로그인 사용자 id */
internal const val FAKE_ME = 1L
