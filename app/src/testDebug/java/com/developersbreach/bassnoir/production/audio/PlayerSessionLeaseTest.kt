package com.developersbreach.bassnoir.production.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSessionLeaseTest {

    @Test
    fun emptyStartupAndMalformedClaimsNeverAuthorize() {
        val lease = PlayerSessionLease()
        assertNull(lease.arm(1))
        assertFalse(lease.current(1))
        lease.opened(0, "example.player")
        lease.opened(-1, "example.player")
        lease.opened(42, "unqualified")
        assertNull(lease.arm(1))
    }

    @Test
    fun oneClaimNeedsExactlyOneActivePlaybackAndFreshArming() {
        val lease = PlayerSessionLease()
        lease.opened(42, "example.player")
        assertFalse(lease.current(1))
        assertNull(lease.arm(0))
        assertNull(lease.arm(2))
        assertEquals(42, lease.arm(1))
        assertTrue(lease.current(1))
        assertFalse(lease.current(0))
    }

    @Test
    fun reusedNumberRequiresFreshArmingAfterClose() {
        val lease = PlayerSessionLease()
        lease.opened(42, "example.player")
        lease.arm(1)
        assertTrue(lease.closed(42, "example.player"))
        lease.opened(42, "example.player")
        assertFalse(lease.current(1))
        assertEquals(42, lease.arm(1))
    }

    @Test
    fun duplicateOpenDoesNotInvalidateButSecondSessionDoes() {
        val lease = PlayerSessionLease()
        lease.opened(42, "example.player")
        lease.arm(1)
        lease.opened(42, "example.player")
        assertTrue(lease.current(1))
        lease.opened(43, "another.player")
        assertFalse(lease.current(1))
        assertNull(lease.arm(1))
    }

    @Test
    fun conflictingOwnerCannotReplaceOrCloseExistingClaim() {
        val lease = PlayerSessionLease()
        lease.opened(42, "example.player")
        lease.arm(1)
        lease.opened(42, "another.player")
        assertFalse(lease.closed(42, "another.player"))
        assertFalse(lease.current(1))
        assertNull(lease.arm(1))
        assertEquals("example.player", lease.owner(42))
    }

    @Test
    fun claimsAndArmingNeverSurviveProcessRecreation() {
        val original = PlayerSessionLease()
        original.opened(42, "example.player")
        original.arm(1)
        val recreated = PlayerSessionLease()
        assertNull(recreated.arm(1))
        assertFalse(recreated.current(1))
    }
}
