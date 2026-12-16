package com.developersbreach.bassnoir.feasibility.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerSessionClaimsTest {

    private fun event(
        id: Int,
        owner: String = "example.player",
        action: AnnouncementAction = AnnouncementAction.OPEN,
    ): RawAnnouncement {
        return RawAnnouncement(
            action = action,
            delivery = AnnouncementDelivery.IMPLICIT,
            receivedAtMs = 0,
            session = id,
            reportedPackage = owner,
            content = null,
            senderPackage = null,
            senderUid = null,
        )
    }

    @Test
    fun activationNeedsOneFreshPositiveSessionAndOnePlayback() {
        val claims = PlayerSessionClaims()
        assertNull(claims.verify("preflight", 0, 1, 0))
        claims.accept(event(id = 0), 0)
        assertNull(claims.verify("preflight", 0, 1, 0))
        claims.accept(event(id = 42), 0)
        assertNull(claims.verify("preflight", 0, 2, 0))
        assertNull(claims.verify("preflight", 0, 1, 300_001))
        assertEquals(42, claims.verify("preflight", 0, 1, 1))
        assertNull(claims.verify("active", 43, 1, 1))
        assertEquals(42, claims.verify("active", 42, 1, 1))
    }

    @Test
    fun closeAndReopenInvalidatesPriorRunEvenWithSameSessionNumber() {
        val claims = PlayerSessionClaims()
        claims.accept(event(id = 42), 0)
        assertEquals(42, claims.verify("preflight", 0, 1, 1))
        claims.accept(event(id = 42, action = AnnouncementAction.CLOSE), 2)
        claims.accept(event(id = 42), 3)
        assertNull(claims.verify("active", 42, 1, 4))
        assertEquals(42, claims.verify("preflight", 0, 1, 4))
    }

    @Test
    fun conflictingOrMultipleClaimsCannotAuthorizeProcessing() {
        val claims = PlayerSessionClaims()
        claims.accept(event(id = 42), 0)
        claims.accept(event(id = 43), 0)
        assertNull(claims.verify("preflight", 0, 1, 1))
        claims.accept(event(id = 43, action = AnnouncementAction.CLOSE), 2)
        claims.accept(event(id = 42, owner = "another.player"), 3)
        assertNull(claims.verify("preflight", 0, 1, 4))
    }
}
