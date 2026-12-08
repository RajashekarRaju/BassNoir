package com.developersbreach.bassnoir.production.backend

import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence

/** Artwork fixtures only. Never registered in a runtime dependency graph. */
object AtlasFixtures {

    private val active = ProcessingEvidence(
        availability = Availability.Available,
        attachment = Attachment.Attached,
        control = NativeControl.Held,
        enabled = NativeEnabled.Enabled,
        depthCapability = DepthCapability.Adjustable,
        actualDepth = 65,
    )
    private val longRoute = ExpectedRoute.Output(
        kind = ExpectedRoute.Kind.Headphones,
        name = "Bose QuietComfort Ultra Headphones",
        bluetooth = true,
    )
    private val base = PlaybackState(request = PlaybackRequest.Awakened, processing = active, expectedRoute = longRoute)
    val modes: Map<String, PlaybackState> = linkedMapOf(
        "active" to base,
        "off" to
            base.copy(
                request = PlaybackRequest.Dormant,
                processing = ProcessingEvidence(
                    availability = Availability.Available,
                    attachment = Attachment.Detached,
                    enabled = NativeEnabled.Disabled,
                ),
            ),
        "starting" to base.copy(processing = ProcessingEvidence(attachment = Attachment.Checking)),
        "waiting" to
            base.copy(
                processing =
                    ProcessingEvidence(availability = Availability.Available, attachment = Attachment.Detached),
            ),
        "blocked" to base.copy(processing = ProcessingEvidence(availability = Availability.Unavailable)),
        "interrupted" to
            base.copy(processing = active.copy(control = NativeControl.Lost, failure = PlaybackFailure.ControlLost)),
    )
    val routes: Map<String, ExpectedRoute> = linkedMapOf(
        "speaker" to ExpectedRoute.Output(kind = ExpectedRoute.Kind.Phone, name = null, bluetooth = false),
        "headphones" to ExpectedRoute.Output(
            kind = ExpectedRoute.Kind.Headphones,
            name = "Wireless headphones",
            bluetooth = true,
        ),
        "earbuds" to ExpectedRoute.Output(
            kind = ExpectedRoute.Kind.Earbuds,
            name = "Wireless earbuds",
            bluetooth = true,
        ),
        "bt_speaker" to ExpectedRoute.Output(kind = ExpectedRoute.Kind.Speaker, name = "JBL Flip 6", bluetooth = true),
        "wired" to ExpectedRoute.Output(
            kind = ExpectedRoute.Kind.Headphones,
            name = "Wired headphones",
            bluetooth = false,
        ),
        "usb" to ExpectedRoute.Output(kind = ExpectedRoute.Kind.Usb, name = "USB audio", bluetooth = false),
        "bt_generic" to ExpectedRoute.Output(
            kind = ExpectedRoute.Kind.Other,
            name = "Bluetooth audio",
            bluetooth = true,
        ),
        "long" to longRoute,
        "unknown" to ExpectedRoute.Unknown,
        "multiple" to ExpectedRoute.Multiple,
        "other" to ExpectedRoute.Output(kind = ExpectedRoute.Kind.Other, name = "Audio output", bluetooth = false),
    )
    val home: Map<String, PlaybackState> = modes.mapKeys { "home_${it.key}" } +
        listOf("bt_speaker", "unknown", "multiple").associate {
            "home_route_$it" to
                base.copy(expectedRoute = routes.getValue(it))
        }
    val depth: Map<String, PlaybackState> = listOf(0, 25, 65, 100).associate {
        "depth_$it" to base.copy(requestedDepth = it)
    } +
        mapOf(
            "depth_dormant" to modes.getValue("off"),
            "depth_fixed" to base.copy(processing = active.copy(depthCapability = DepthCapability.Fixed)),
        )
    val routeStates = routes.mapKeys { "route_${it.key}" }.mapValues {
        base.copy(expectedRoute = it.value)
    }
}
