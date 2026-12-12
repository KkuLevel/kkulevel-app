package com.kkulevel.kkulevel.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class KkuRouteTest {
    @Test
    fun createdAppointmentOpensDetailAndJoinedAppointmentOpensLevelInput() {
        assertEquals(KkuRoute.AppointmentDetail(7), appointmentDestination(7, AppointmentEntry.Created, false))
        assertEquals(KkuRoute.LevelInput(7), appointmentDestination(7, AppointmentEntry.Joined, false))
    }

    @Test
    fun eitherEntryCanShowTheNotificationPromptOverAppointmentDetail() {
        for (entry in AppointmentEntry.entries) {
            assertEquals(KkuRoute.AppointmentDetail(7, showNotificationPermission = true), appointmentDestination(7, entry, true))
        }
    }

    @Test
    fun joinedAppointmentOpensLevelInputOverDetail() {
        assertEquals(
            listOf(KkuRoute.AppointmentDetail(7), KkuRoute.LevelInput(7)),
            appointmentEntryRoutes(7, AppointmentEntry.Joined, false),
        )
    }

    @Test
    fun otherEntriesOpenOnlyTheirDestination() {
        assertEquals(listOf(KkuRoute.AppointmentDetail(7)), appointmentEntryRoutes(7, AppointmentEntry.Created, false))
        for (entry in AppointmentEntry.entries) {
            assertEquals(
                listOf(KkuRoute.AppointmentDetail(7, showNotificationPermission = true)),
                appointmentEntryRoutes(7, entry, true),
            )
        }
    }
}
