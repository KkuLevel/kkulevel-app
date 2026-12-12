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

    @Test
    fun friendRequestPushOpensTheFriendsTabWithoutAnAppointmentId() {
        assertEquals(PushTarget.Friends, pushTarget("friends", "friend_request", null))
        assertEquals(PushTarget.Friends, pushTarget("friends", null, null))
        assertEquals(PushTarget.Friends, pushTarget(null, "friend_request", null))
    }

    @Test
    fun appointmentPushesKeepTheirRoutesAndOtherPushesWithoutAnAppointmentIdAreIgnored() {
        assertEquals(PushTarget.Route(KkuRoute.LevelInput(7)), pushTarget("level_input", "submitted", "7"))
        assertEquals(PushTarget.Route(KkuRoute.Result(7)), pushTarget("result", "result", "7"))
        assertEquals(PushTarget.Route(KkuRoute.Feedback(7)), pushTarget("feedback", "feedback_request", "7"))
        assertNull(pushTarget("result", "result", null))
        assertNull(pushTarget("appointment_invite", "appointment_invite", null))
        assertNull(pushTarget(null, "event", null))
        assertNull(pushTarget(null, null, null))
    }

    @Test
    fun foregroundFriendRequestShowsTheBodyAndOtherPushesShowTheTitle() {
        assertEquals("지훈님이 친구 요청을 보냈어요", foregroundPushText(PushTarget.Friends, "친구 요청", "지훈님이 친구 요청을 보냈어요"))
        assertEquals("친구 요청", foregroundPushText(PushTarget.Friends, "친구 요청", null))
        val result = PushTarget.Route(KkuRoute.Result(7))
        assertEquals("결과가 나왔어요", foregroundPushText(result, "결과가 나왔어요", "결과가 나왔어요: 오늘은 너 기준 4"))
        assertNull(foregroundPushText(result, null, "본문"))
    }
}
