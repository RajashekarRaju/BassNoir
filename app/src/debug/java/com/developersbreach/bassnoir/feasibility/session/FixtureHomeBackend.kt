package com.developersbreach.bassnoir.feasibility.session

import com.developersbreach.bassnoir.production.domain.Attachment
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.DepthCapability
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.NativeControl
import com.developersbreach.bassnoir.production.domain.NativeEnabled
import com.developersbreach.bassnoir.production.domain.PlaybackBackend
import com.developersbreach.bassnoir.production.domain.PlaybackCommand
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.ProcessingEvidence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One operator-authorized fixture run, scoped to the Diagnostics Home dialog. */
internal class FixtureHomeBackend(
    private val attachment: ExternalAttachment,
    private val scope: CoroutineScope,
    private val confirm: suspend (SessionAnnouncement) -> FixtureLease?,
    private val routeAtArm: String,
    armed: ExternalAttachmentState,
    override val expectedRoute: StateFlow<ExpectedRoute>,
) : PlaybackBackend {

    private val runId = checkNotNull(armed.runId)
    private val candidate = checkNotNull(armed.candidate)
    private val mutableProcessing = MutableStateFlow(
        ProcessingEvidence(
            availability = Availability.Available,
            attachment = Attachment.Detached,
            enabled = NativeEnabled.Disabled,
            depthCapability = DepthCapability.Adjustable,
        ),
    )
    override val processing = mutableProcessing.asStateFlow()
    private var request = PlaybackRequest.Dormant
    private var generation = 0L
    private var attaching: Job? = null
    private var pendingDepth: Int? = null
    private var activated = false

    init {
        check(armed.fixtureHome && armed.lease != null && routeAtArm.startsWith("expected:"))
        scope.launch {
            attachment.state.collect {
                reconcile()
            }
        }
    }

    override fun submit(
        command: PlaybackCommand,
    ) {
        when (command) {
            is PlaybackCommand.Request -> {
                if (command.generation <= generation) return
                generation = command.generation
                request = command.request
                attaching?.cancel()
                pendingDepth = null
                if (request == PlaybackRequest.Awakened) {
                    attaching = scope.launch { awaken() }
                } else {
                    scope.launch {
                        if (request == PlaybackRequest.Dormant && generation == command.generation) {
                            finish(reason = "user")
                            reconcile()
                        }
                    }
                }
            }

            is PlaybackCommand.Depth -> {
                if (command.generation != generation || request != PlaybackRequest.Awakened ||
                    !attachment.state.value.labProbe.awakened || !ownsRun()
                ) {
                    return
                }
                pendingDepth = command.depth
                scope.launch { reconcile() }
            }
        }
    }

    fun close() {
        attaching?.cancel()
        pendingDepth = null
        finish(reason = "fixture_home_closed")
    }

    private suspend fun awaken() {
        if (!ownsRun()) {
            reconcile()
            return
        }
        val confirmed = confirm(candidate)
        if (!ownsRun() || !attachment.verifyRoute(expected = routeAtArm)) return
        attachment.startEffect(confirmed = confirmed)
        if (ownsRun() && !attachment.state.value.labProbe.awakened) {
            finish(reason = "fixture_home_preflight_failed")
        }
        reconcile()
    }

    private fun reconcile() {
        val current = attachment.state.value
        val probe = current.labProbe
        val live = ownsRun()
        val active = live && !current.finishing && probe.awakened
        if (active) activated = true
        val cleanupUnconfirmed = !live && current.nativeCleanup in
            setOf(NativeCleanup.Pending, NativeCleanup.Unconfirmed, NativeCleanup.Failed)
        val failure = when {
            cleanupUnconfirmed -> PlaybackFailure.ReleaseFailed
            live || request == PlaybackRequest.Dormant -> null
            activated -> PlaybackFailure.ServiceFailed
            else -> PlaybackFailure.AttachFailed
        }
        mutableProcessing.value = ProcessingEvidence(
            generation = generation,
            availability = if (live) Availability.Available else Availability.Unavailable,
            attachment = when {
                active -> Attachment.Attached
                cleanupUnconfirmed || current.finishing -> Attachment.Unknown
                live && request == PlaybackRequest.Awakened -> Attachment.Checking
                else -> Attachment.Detached
            },
            control = if (active) NativeControl.Held else NativeControl.Unknown,
            enabled = when {
                active -> NativeEnabled.Enabled
                cleanupUnconfirmed || current.finishing -> NativeEnabled.Unknown
                else -> NativeEnabled.Disabled
            },
            depthCapability = DepthCapability.Adjustable,
            actualDepth = probe.depth.takeIf { active },
            failure = failure,
        )
        val depth = pendingDepth ?: return
        if (active && request == PlaybackRequest.Awakened && (depth == 0 || current.mixReadyForBoost)) {
            pendingDepth = null
            if (attachment.verifyRoute(expected = routeAtArm)) {
                attachment.depth(value = depth)
            }
        }
    }

    private fun ownsRun(): Boolean {
        val current = attachment.state.value
        return current.runId == runId && current.fixtureHome
    }

    private fun finish(
        reason: String,
    ) {
        if (ownsRun()) attachment.finish(reason = reason)
    }
}
