package com.developersbreach.bassnoir.production.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRecoveryTest {

    @Test
    fun sameSessionDifferentPlayerMalformedOrMissingEvidenceNeverClearsUncertainty() {
        assertFalse(SessionRecovery.replaced("42|example.player", 42, "example.player"))
        assertFalse(SessionRecovery.replaced("42|example.player", 43, "another.player"))
        assertFalse(SessionRecovery.replaced("42|example.player", 0, "example.player"))
        assertFalse(SessionRecovery.replaced(null, 43, "example.player"))
        assertFalse(SessionRecovery.replaced("invalid", 43, "example.player"))
        assertFalse(SessionRecovery.replaced("-1|example.player", 43, "example.player"))
    }

    @Test
    fun onlyDifferentPositiveLeaseFromSamePlayerRetiresOldLease() {
        assertTrue(SessionRecovery.replaced("42|example.player", 43, "example.player"))
    }
}
