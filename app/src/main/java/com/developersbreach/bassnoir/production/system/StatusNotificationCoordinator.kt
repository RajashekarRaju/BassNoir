package com.developersbreach.bassnoir.production.system

import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.feature.notifications.NotificationsDelivery
import com.developersbreach.bassnoir.feature.notifications.NotificationsDeliveryFailure
import com.developersbreach.bassnoir.feature.notifications.NotificationsDeliveryState
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PreferenceInitialization
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Main-thread process presentation. Never dispatches audio commands or keeps processing alive. */
internal class StatusNotificationCoordinator(
    private val playback: StateFlow<PlaybackState>,
    private val preferences: AppPreferencesRepository,
    private val sink: StatusNotificationSink,
    private val scope: CoroutineScope,
) : NotificationsDelivery {

    private val mutableState = MutableStateFlow(NotificationsDeliveryState())
    override val state = mutableState.asStateFlow()
    private var started = false
    private var observing = false
    private var initialClearPending = true
    private var saved: AppPreferenceRead? = null
    private var lastContent: StatusNotificationContent? = null
    private var dismissedGeneration: Long? = null
    private var preferenceJob: Job? = null
    private var playbackJob: Job? = null
    private var heartbeatJob: Job? = null
    private var depthJob: Job? = null

    fun start() {
        if (started) return
        started = true
        observing = sink.observe(::refresh)
        render()
        observePreferences()
        playbackJob = scope.launch { playback.collect { render() } }
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(RenewAfterMillis.milliseconds)
                if (state.value.published) render(renew = true)
            }
        }
    }

    override fun refresh() {
        if (!started) return
        if (!observing) observing = sink.observe(::refresh)
        if (preferenceJob?.isActive != true) observePreferences()
        render(renew = true)
    }

    fun dismiss(
        generation: Long,
    ) {
        if (!started || generation != playback.value.processing.generation) return
        dismissedGeneration = generation
        render()
    }

    private fun observePreferences() {
        preferenceJob?.cancel()
        preferenceJob = scope.launch {
            preferences.appPreferences.collect {
                saved = it
                render()
            }
        }
    }

    private fun render(
        renew: Boolean = false,
    ) {
        if (!started) return
        if (initialClearPending) {
            if (!sink.cancel()) {
                mutableState.value = NotificationsDeliveryState(failure = NotificationsDeliveryFailure.Cancel)
                return
            }
            initialClearPending = false
        }
        val access = if (observing) sink.access() else NotificationAccess.Failed
        val available = access == NotificationAccess.Allowed
        val read = saved
        val confirmed = (read as? AppPreferenceRead.Available)?.value
        val current = playback.value
        val dismissed = dismissedGeneration == current.processing.generation
        val failure = when {
            access == NotificationAccess.Failed -> {
                NotificationsDeliveryFailure.Access
            }

            read is AppPreferenceRead.Failed -> {
                NotificationsDeliveryFailure.Preferences
            }

            current.preferenceInitialization == PreferenceInitialization.Failed -> {
                NotificationsDeliveryFailure.Preferences
            }

            else -> {
                null
            }
        }
        if (!available || confirmed?.onboardingComplete != true || dismissed || failure != null ||
            current.preferenceInitialization == PreferenceInitialization.Loading
        ) {
            depthJob?.cancel()
            lastContent = null
            val cleared = sink.cancel()
            mutableState.value = NotificationsDeliveryState(
                permissionEnabled = available,
                dismissed = dismissed,
                failure = if (cleared) failure else NotificationsDeliveryFailure.Cancel,
            )
            return
        }
        val content = current.toStatusNotificationContent(confirmed.showDepthInStatus)
        if (content == lastContent && state.value.published && !renew) return
        val previous = lastContent
        // Coalesce slider-only updates; status, ownership and visibility changes are immediate.
        if (!renew && previous != null && content.copy(depth = previous.depth) == previous &&
            content.depth != null && previous.depth != null
        ) {
            depthJob?.cancel()
            depthJob = scope.launch {
                delay(DepthUpdateDelayMillis.milliseconds)
                depthJob = null
                render(renew = true)
            }
            return
        }
        depthJob?.cancel()
        if (sink.post(content)) {
            lastContent = content
            mutableState.value = NotificationsDeliveryState(permissionEnabled = true, published = true)
        } else {
            lastContent = null
            val failure = if (sink.cancel()) {
                NotificationsDeliveryFailure.Publish
            } else {
                NotificationsDeliveryFailure.Cancel
            }
            mutableState.value = NotificationsDeliveryState(permissionEnabled = true, failure = failure)
        }
    }

    fun close() {
        started = false
        preferenceJob?.cancel()
        playbackJob?.cancel()
        heartbeatJob?.cancel()
        depthJob?.cancel()
        sink.close()
        sink.cancel()
    }

    companion object {
        const val LeaseMillis = 30_000L
        const val RenewAfterMillis = 10_000L
        const val DepthUpdateDelayMillis = 250L
    }
}
