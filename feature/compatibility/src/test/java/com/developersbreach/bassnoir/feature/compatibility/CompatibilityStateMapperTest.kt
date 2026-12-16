package com.developersbreach.bassnoir.feature.compatibility

import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CompatibilityStateMapperTest {

    @Test
    fun expectedRouteCannotCreateAnActiveProcessingClaim() {
        val dormant = PlaybackState()
        val routed = dormant.copy(
            expectedRoute = ExpectedRoute.Output(kind = ExpectedRoute.Kind.Usb, name = null, bluetooth = false),
        )
        assertEquals(dormant.toCompatibilityState().status, routed.toCompatibilityState().status)
        assertNotEquals(dormant.toCompatibilityState().expectedRoute, routed.toCompatibilityState().expectedRoute)
        val unavailable = routed.copy(
            request = PlaybackRequest.Awakened,
            processing = ProcessingEvidence(availability = Availability.Unavailable),
        )
        assertNotEquals(routed.toCompatibilityState().status, unavailable.toCompatibilityState().status)
    }
}
