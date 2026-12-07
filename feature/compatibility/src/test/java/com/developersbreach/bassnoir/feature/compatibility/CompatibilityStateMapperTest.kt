package com.developersbreach.bassnoir.feature.compatibility
import com.developersbreach.bassnoir.production.domain.*
import org.junit.Assert.*
import org.junit.Test
class CompatibilityStateMapperTest {
    @Test fun expectedRouteCannotCreateAnActiveProcessingClaim() {
        val dormant = PlaybackState()
        val routed = dormant.copy(expectedRoute = ExpectedRoute.Output(ExpectedRoute.Kind.Usb, null, false))
        assertEquals(dormant.toCompatibilityState().status, routed.toCompatibilityState().status)
        assertNotEquals(dormant.toCompatibilityState().expectedRoute, routed.toCompatibilityState().expectedRoute)
        val unavailable = routed.copy(request = PlaybackRequest.Awakened, processing = ProcessingEvidence(availability = Availability.Unavailable))
        assertNotEquals(routed.toCompatibilityState().status, unavailable.toCompatibilityState().status)
    }
}
