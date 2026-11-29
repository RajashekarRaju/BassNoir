package com.developersbreach.bassnoir.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoirNavigationTest {
    @Test
    fun detailsCanOpenFromHomeAndRepeatedTargetsLeaveTheRouteUnchanged() {
        val home = NoirRoute.Home
        val details = NoirRoute.ServiceStatus
        assertEquals(details, NoirNavigation.navigate(home, details))
        assertEquals(details, NoirNavigation.navigate(details, details))
        assertEquals(details, NoirNavigation.navigate(details, home))
        assertEquals(home, NoirNavigation.back(details))
        assertNull(NoirNavigation.back(home))
    }
}
