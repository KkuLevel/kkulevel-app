package com.kkulevel.common.error

import java.time.Duration

private const val NANOS_TO_ROUND_UP = 999_999_999L

/** `Retry-After` 헤더 값(초)이에요. 그보다 일찍 다시 보내 또 막히지 않게 올림하고, 0초로 보내지 않아요. */
fun retryAfterSeconds(wait: Duration): Long = wait.plusNanos(NANOS_TO_ROUND_UP).seconds.coerceAtLeast(1)
