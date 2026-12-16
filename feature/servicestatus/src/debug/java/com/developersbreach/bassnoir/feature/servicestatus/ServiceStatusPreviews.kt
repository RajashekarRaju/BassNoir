package com.developersbreach.bassnoir.feature.servicestatus

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.servicestatus.screen.ServiceStatusScreen
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence

@Preview(name = "status_blocked", widthDp = 390)
@Composable
fun UnavailableStatusPreview() {
    ServiceStatusScreen(
        state = PlaybackState(
            request = PlaybackRequest.Awakened,
            processing = ProcessingEvidence(availability = Availability.Unavailable),
        ).toServiceStatus(),
        onEvent = {},
    )
}

@Preview(name = "status_interrupted", widthDp = 390)
@Composable
fun FailedCleanupStatusPreview() {
    ServiceStatusScreen(
        state = PlaybackState(
            releaseRequested = true,
            processing = ProcessingEvidence(failure = PlaybackFailure.ReleaseFailed),
        ).toServiceStatus(),
        onEvent = {},
    )
}
