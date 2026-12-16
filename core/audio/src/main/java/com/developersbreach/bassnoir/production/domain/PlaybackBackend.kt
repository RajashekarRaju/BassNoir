package com.developersbreach.bassnoir.production.domain

import kotlinx.coroutines.flow.StateFlow

sealed interface PlaybackCommand {
    data class Request(
        val generation: Long,
        val request: PlaybackRequest,
        val depth: Int,
    ) : PlaybackCommand

    data class Depth(
        val generation: Long,
        val depth: Int,
    ) : PlaybackCommand
}

/**
 * Runtime boundary. Commands are delivered in order on the main thread and must return promptly.
 * An adapter serializes its native work, cancels or cleans up superseded requests, and emits
 * authoritative observations tagged with their request generation. A Depth command replaces the
 * pending preference. The adapter applies it only when a session is adjustable and authorized.
 * Route reporting is independent.
 */
interface PlaybackBackend {
    val requiresMonitoringPermission: Boolean get() = false
    val supportsCleanupVerification: Boolean get() = false
    val processing: StateFlow<ProcessingEvidence>
    val expectedRoute: StateFlow<ExpectedRoute>

    fun submit(
        command: PlaybackCommand,
    )

    /** Explicit read-only recovery; must never attach or reclaim an effect. */
    fun verifyCleanup(
        generation: Long,
    ) { }
}
