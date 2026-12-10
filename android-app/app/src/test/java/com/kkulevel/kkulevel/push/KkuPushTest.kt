package com.kkulevel.kkulevel.push

import com.kkulevel.kkulevel.navigation.KkuRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KkuPushTest {
    @Test
    fun recognizedPayloadsUseTheExpectedScreenAndInvalidPayloadsAreIgnored() {
        assertEquals(KkuRoute.LevelInput(7), pushDestination("level_input", "7"))
        assertEquals(KkuRoute.Result(7), pushDestination("result", "7"))
        assertEquals(KkuRoute.Feedback(7), pushDestination("feedback", "7"))
        assertNull(pushDestination("result", "0"))
        assertNull(pushDestination("result", null))
        assertNull(pushDestination("unknown", "7"))
    }
}
