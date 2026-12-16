package com.developersbreach.bassnoir.feature.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class OnboardingNotificationPolicyTest {

    @Test
    fun everyAccessStateHasTheExpectedActionHierarchy() {
        for (access in OnboardingNotificationAccess.entries) {
            val expectedPrimary = if (access == OnboardingNotificationAccess.NotRequested) {
                OnboardingNotificationAction.Request
            } else {
                OnboardingNotificationAction.Continue
            }
            assertEquals(expectedPrimary, access.primaryAction())
            if (access in
                setOf(
                    OnboardingNotificationAccess.Unavailable,
                    OnboardingNotificationAccess.Granted,
                    OnboardingNotificationAccess.LegacyEnabled,
                )
            ) {
                assertEquals(null, access.secondaryLabel())
            } else {
                assertNotNull(access.secondaryLabel())
            }
        }
    }

    @Test
    fun unavailableNeverRequestsRegardlessOfPermissionOrBlocking() {
        for (granted in listOf(true, false)) {
            val snapshot = OnboardingNotificationSnapshot(granted = granted, revokedByPolicy = true, appEnabled = false)
            val access = snapshot.toNotificationAccess()
            assertEquals(OnboardingNotificationAccess.Unavailable, access)
            assertEquals(OnboardingNotificationAction.Continue, access.primaryAction())
            assertEquals(null, access.secondaryLabel())
        }
    }

    @Test
    fun denialDismissalAndPermanentBlockingRemainDistinct() {
        val initial = OnboardingNotificationSnapshot(permissionFlowAvailable = true)
        assertEquals(OnboardingNotificationAccess.NotRequested, initial.toNotificationAccess())
        assertEquals(
            OnboardingNotificationAccess.Dismissed,
            initial.copy(requestedBefore = true).toNotificationAccess(),
        )
        val denied = initial.copy(requestedBefore = true, denialConfirmed = true, shouldShowRationale = true)
        assertEquals(OnboardingNotificationAccess.Denied, denied.toNotificationAccess())
        assertEquals(OnboardingNotificationAction.Continue, denied.toNotificationAccess().primaryAction())
        assertEquals(OnboardingNotificationAction.Request, denied.toNotificationAccess().secondaryAction())
        assertEquals(
            OnboardingNotificationAccess.SettingsRequired,
            denied.copy(shouldShowRationale = false).toNotificationAccess(),
        )
    }

    @Test
    fun refreshedGrantAppAndChannelStateOverrideOldRequestHistory() {
        val granted = OnboardingNotificationSnapshot(
            permissionFlowAvailable = true,
            granted = true,
            requestedBefore = true,
            denialConfirmed = true,
        )
        assertEquals(OnboardingNotificationAccess.Granted, granted.toNotificationAccess())
        assertEquals(
            OnboardingNotificationAccess.SettingsRequired,
            granted.copy(appEnabled = false).toNotificationAccess(),
        )
        assertEquals(
            OnboardingNotificationAccess.SettingsRequired,
            granted.copy(channelEnabled = false).toNotificationAccess(),
        )
        assertEquals(
            OnboardingNotificationAccess.Granted,
            granted.copy(appEnabled = true, channelEnabled = true).toNotificationAccess(),
        )
    }

    @Test
    fun legacyChecksActualAvailabilityAndAlwaysAllowsContinuation() {
        val legacy = OnboardingNotificationSnapshot(permissionFlowAvailable = true, runtimePermissionRequired = false)
        assertEquals(OnboardingNotificationAccess.LegacyEnabled, legacy.toNotificationAccess())
        val blocked = legacy.copy(appEnabled = false).toNotificationAccess()
        assertEquals(OnboardingNotificationAccess.LegacyBlocked, blocked)
        assertEquals(OnboardingNotificationAction.Continue, blocked.primaryAction())
        assertEquals(OnboardingNotificationAction.Settings, blocked.secondaryAction())
        assertEquals(
            OnboardingNotificationAccess.LegacyBlocked,
            legacy.copy(channelEnabled = false).toNotificationAccess(),
        )
    }
}
