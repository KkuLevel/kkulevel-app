package com.kkulevel.kkulevel.data.remote

import kotlinx.coroutines.delay
import java.io.IOException

/** 서버에 닿지 못했을 때 다시 시도하는 최대 횟수와 첫 대기 시간이에요 (Flutter `retryOnlyNetworkErrors`와 같아요) */
private const val MAX_RETRIES = 3
private const val FIRST_DELAY_MILLIS = 200L

/**
 * 서버에 닿지 못했을 때(IOException)만 200, 400, 800ms 뒤에 세 번까지 다시 시도해요.
 * 서버가 답한 에러(HttpException)는 다시 해도 같아서 바로 던져요.
 * 공통 네트워크(`KkuNetwork`)는 서버가 답한 에러를 HttpException으로 던지므로 다시 시도하지 않아요.
 * 서버가 답한 에러를 OkHttp 인터셉터에서 IOException 하위 타입으로 바꿔 던지면 안 돼요.
 * [wait]는 테스트에서 바꿔 끼울 수 있어요.
 */
internal suspend fun <T> retryOnNetworkError(
    wait: suspend (Long) -> Unit = { delay(it) },
    block: suspend () -> T,
): T {
    var retryCount = 0
    while (true) {
        try {
            return block()
        } catch (e: IOException) {
            if (retryCount >= MAX_RETRIES) throw e
            wait(FIRST_DELAY_MILLIS shl retryCount)
            retryCount++
        }
    }
}
