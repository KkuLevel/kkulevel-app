package com.kkulevel.kkulevel.push

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KkuNotificationPromptTest {
    @Test
    fun snoozingExpiresAfterSevenDaysAndARealPermissionRequestDoesNotRepeat() {
        assertFalse(canPrompt(true, false, false, SNOOZE_MILLIS, SNOOZE_MILLIS - 1))
        assertTrue(canPrompt(true, false, false, SNOOZE_MILLIS, SNOOZE_MILLIS))
        assertFalse(canPrompt(true, false, true, 0, SNOOZE_MILLIS))
        assertFalse(canPrompt(true, true, false, 0, SNOOZE_MILLIS))
    }
}
