package com.developersbreach.bassnoir.production.backend

import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory simulation for explicit preview and test hosts. It owns no Android audio resources. */
class PreviewPlaybackBackend(
    route: ExpectedRoute,
    private val requestedResult: ProcessingEvidence = PreviewActive,
) : PlaybackBackend {

    private val observations = MutableStateFlow(
        ProcessingEvidence(
            availability = requestedResult.availability,
            attachment = Attachment.Detached,
            enabled = NativeEnabled.Disabled,
            depthCapability = requestedResult.depthCapability,
        ),
    )
    override val processing = observations.asStateFlow()
    override val expectedRoute = MutableStateFlow(route).asStateFlow()

    override fun submit(
        command: PlaybackCommand,
    ) {
        when (command) {
            is PlaybackCommand.Request -> {
                observations.value = if (command.request == PlaybackRequest.Awakened) {
                    requestedResult.copy(
                        generation = command.generation,
                        actualDepth = if (requestedResult.enabled == NativeEnabled.Enabled &&
                            requestedResult.depthCapability == DepthCapability.Adjustable
                        ) {
                            command.depth
                        } else {
                            null
                        },
                    )
                } else {
                    ProcessingEvidence(
                        generation = command.generation,
                        availability = requestedResult.availability,
                        attachment = Attachment.Detached,
                        enabled = NativeEnabled.Disabled,
                        depthCapability = requestedResult.depthCapability,
                    )
                }
            }

            is PlaybackCommand.Depth -> {
                val current = observations.value
                if (current.generation == command.generation && current.enabled == NativeEnabled.Enabled &&
                    current.depthCapability == DepthCapability.Adjustable
                ) {
                    observations.value = current.copy(actualDepth = command.depth)
                }
            }
        }
    }

    companion object {
        private val PreviewActive = ProcessingEvidence(
            availability = Availability.Available,
            attachment = Attachment.Attached,
            control = NativeControl.Held,
            enabled = NativeEnabled.Enabled,
            depthCapability = DepthCapability.Adjustable,
        )
    }
}
