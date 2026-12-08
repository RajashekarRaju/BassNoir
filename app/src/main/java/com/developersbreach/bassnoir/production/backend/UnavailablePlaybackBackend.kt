package com.developersbreach.bassnoir.production.backend

import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class UnavailablePlaybackBackend(
    override val expectedRoute: StateFlow<ExpectedRoute> =
        MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown).asStateFlow(),
) : PlaybackBackend {

    private val unavailable = ProcessingEvidence(
        availability = Availability.Unavailable,
        attachment = Attachment.Detached,
        enabled = NativeEnabled.Disabled,
    )
    private val observations = MutableStateFlow(unavailable)
    override val processing = observations.asStateFlow()

    override fun submit(
        command: PlaybackCommand,
    ) {
        if (command is PlaybackCommand.Request) {
            observations.value = unavailable.copy(generation = command.generation)
        }
    }
}
