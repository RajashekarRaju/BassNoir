package com.developersbreach.bassnoir.feasibility.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupervisedVerificationTest {

    @Test
    fun zeroSessionIsValidOnlyForReadOnlyGlobalCleanupVerification() {
        assertTrue(acceptsVerifiedSession(phase = "cleanup", session = 0))
        assertTrue(acceptsVerifiedSession(phase = "cleanup", session = 42))
        assertFalse(acceptsVerifiedSession(phase = "preflight", session = 0))
        assertFalse(acceptsVerifiedSession(phase = "active", session = 0))
        assertFalse(acceptsVerifiedSession(phase = "unknown", session = 42))
        for (phase in listOf("cleanup", "preflight", "active")) {
            assertFalse(acceptsVerifiedSession(phase = phase, session = -1))
        }
        assertTrue(acceptsVerifiedSession(phase = "preflight", session = 42))
        assertTrue(acceptsVerifiedSession(phase = "active", session = 42))
    }
}
