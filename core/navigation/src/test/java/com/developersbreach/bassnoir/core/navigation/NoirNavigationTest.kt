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

    @Test
    fun onboardingCannotEnterHomeBeforeCompletionAndSupportingBackStackKeepsTheCaller() {
        assertEquals(NoirRoute.Welcome, NoirNavigation.navigate(NoirRoute.Welcome, NoirRoute.Home))
        assertEquals(
            NoirRoute.Permissions,
            NoirNavigation.navigate(NoirRoute.OnboardingCompatibility, NoirRoute.Permissions),
        )
        val start = listOf(NoirRoute.Home, NoirRoute.Settings, NoirRoute.Compatibility)
        val details = NoirNavigation.push(start, NoirRoute.ServiceStatus)
        assertEquals(start, details.dropLast(1))
        val revisit = NoirNavigation.push(details, NoirRoute.Compatibility)
        assertEquals(start, revisit)
        assertEquals(start, NoirNavigation.push(start, NoirRoute.Permissions))
    }

    @Test
    fun restoredRoutesRejectUnknownRootsAndInvalidTransitions() {
        assertEquals(listOf(NoirRoute.Home), NoirNavigation.restore(listOf("obsolete"), true))
        assertEquals(listOf(NoirRoute.Welcome), NoirNavigation.restore(listOf("Home", "Settings"), false))
        assertEquals(listOf(NoirRoute.Home), NoirNavigation.restore(listOf("Home", "Permissions", "Settings"), true))
        assertEquals(
            listOf(NoirRoute.Home, NoirRoute.Settings, NoirRoute.Notifications),
            NoirNavigation.restore(listOf("Home", "Settings", "Notifications"), true),
        )
    }
}
