package com.developersbreach.bassnoir.production.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RouteListenerRegistrationTest {

    @Test
    fun partialStartRollsBackAndRepeatedStopIsSafe() {
        val events = mutableListOf<String>()
        var fail = true
        val listeners = RouteListenerRegistration(
            registerDevices = { events.add("devices added") },
            unregisterDevices = { events.add("devices removed") },
            registerRouter = {
                if (fail) error("router unavailable")
                events.add("router added")
            },
            unregisterRouter = { events.add("router removed") },
        )
        assertThrows(IllegalStateException::class.java) { listeners.start() }
        assertEquals(listOf("devices added", "devices removed"), events)
        events.clear()
        fail = false
        listeners.start()
        listeners.start()
        listeners.stop()
        listeners.stop()
        assertEquals(listOf("devices added", "router added", "router removed", "devices removed"), events)
    }
}
