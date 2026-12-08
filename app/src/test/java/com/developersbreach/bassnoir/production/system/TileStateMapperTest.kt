package com.developersbreach.bassnoir.production.system

import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import org.junit.Assert.assertEquals
import org.junit.Test

class TileStateMapperTest {

    @Test
    fun requestOrAttachmentAloneNeverProducesAnActiveTile() {
        val request = PlaybackState(request = PlaybackRequest.Awakened)
        assertEquals(TileAvailability.Inactive, request.toTilePresentation().availability)
        assertEquals(
            TileAvailability.Inactive,
            request
                .copy(processing = ProcessingEvidence(attachment = Attachment.Attached))
                .toTilePresentation()
                .availability,
        )
        assertEquals(
            TileAvailability.Active,
            request
                .copy(
                    processing = ProcessingEvidence(
                        availability = Availability.Available,
                        attachment = Attachment.Attached,
                        enabled = NativeEnabled.Enabled,
                        control = NativeControl.Held,
                    ),
                ).toTilePresentation()
                .availability,
        )
    }

    @Test
    fun withheldBackendAndUnconfirmedCleanupRemainUnavailable() {
        val dormant = PlaybackState(processing = ProcessingEvidence(availability = Availability.Unavailable))
        assertEquals(TileAvailability.Unavailable, dormant.toTilePresentation().availability)
        assertEquals(R.string.tile_unavailable, dormant.toTilePresentation().label)
        assertEquals(
            TileAvailability.Unavailable,
            PlaybackState(releaseRequested = true).toTilePresentation().availability,
        )
        assertEquals(
            TileAvailability.Unavailable,
            PlaybackState(
                processing = ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed),
            ).toTilePresentation().availability,
        )
    }
}
