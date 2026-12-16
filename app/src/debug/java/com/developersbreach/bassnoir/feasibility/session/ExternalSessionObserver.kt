package com.developersbreach.bassnoir.feasibility.session

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class PlaybackAttributes(
    val usage: Int,
    val contentType: Int,
    val flags: Int,
)

internal interface ExternalSessionPlatform {
    fun registerAnnouncements(
        receive: (RawAnnouncement) -> Unit,
    ): AutoCloseable

    fun registerPlayback(
        receive: (List<PlaybackAttributes>) -> Unit,
    ): AutoCloseable

    fun playbackSnapshot(): List<PlaybackAttributes>

    fun expectedRoute(): String
}

internal enum class ObservationRegistration {
    STOPPED,
    REGISTERED,
    UNAVAILABLE,
}

internal data class ObservationNote(
    val receivedAtMs: Long,
    val playbackSource: String? = null,
    val playbackCount: Int? = null,
    val announcement: SessionAnnouncement? = null,
)

internal data class ExternalObservationState(
    val id: String? = null,
    val running: Boolean = false,
    val receiver: ObservationRegistration = ObservationRegistration.STOPPED,
    val playback: ObservationRegistration = ObservationRegistration.STOPPED,
    val snapshot: List<PlaybackAttributes> = emptyList(),
    val openCount: Int = 0,
    val closeCount: Int = 0,
    val history: List<ObservationNote> = emptyList(),
    val error: String? = null,
)

// Callbacks run on the main thread. The ID also rejects callbacks queued before Stop.
internal class ExternalSessionObserver(
    private val platform: ExternalSessionPlatform,
    private val log: (event: String, runId: String, details: String) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val elapsed: () -> Long,
    private val historyLimit: Int = 24,
    private val onAnnouncement: (SessionAnnouncement) -> Unit = {},
) {

    private val mutableState = MutableStateFlow(ExternalObservationState())
    val state = mutableState.asStateFlow()
    private val announcements = AnnouncementHistory()
    private var receiver: AutoCloseable? = null
    private var callback: AutoCloseable? = null
    private var startedAt = 0L

    fun start() {
        if (state.value.running) return
        val id = UUID.randomUUID().toString()
        announcements.clear()
        startedAt = elapsed()
        mutableState.value = ExternalObservationState(id = id, running = true)
        log("EXTERNAL_OBSERVER_START", id, "observer_state=starting route=${platform.expectedRoute()}")
        receiver = register(label = "receiver", id = id) {
            platform.registerAnnouncements {
                accept(id = id, raw = it)
            }
        }
        callback = register(label = "playback_callback", id = id) {
            platform.registerPlayback {
                updatePlayback(id = id, source = "callback", snapshot = it)
            }
        }
        mutableState.value =
            state.value.copy(receiver = registration(handle = receiver), playback = registration(handle = callback))
        log(
            "EXTERNAL_OBSERVER_REGISTRATION",
            id,
            "observer_state=observing receiver=${state.value.receiver} playback_callback=${state.value.playback}",
        )
        try {
            updatePlayback(id = id, source = "initial_query", snapshot = platform.playbackSnapshot())
        } catch (error: RuntimeException) {
            report(id = id, operation = "initial_query", error = error)
        }
    }

    fun stop(
        reason: String = "user",
    ) {
        val current = state.value
        val id = current.id ?: return
        if (!current.running) return
        mutableState.value = current.copy(
            running = false,
            receiver = ObservationRegistration.STOPPED,
            playback = ObservationRegistration.STOPPED,
        )
        val receiverReleased = release(id = id, label = "receiver", handle = receiver)
        val callbackReleased = release(id = id, label = "playback_callback", handle = callback)
        receiver = null
        callback = null
        announcements.clear()
        val healthy = current.receiver == ObservationRegistration.REGISTERED &&
            current.playback == ObservationRegistration.REGISTERED && state.value.error == null
        val completionStatus = when {
            !healthy -> "observer_error"
            reason == "user" -> "completed"
            else -> "stopped_by_lifecycle"
        }
        log(
            "EXTERNAL_OBSERVER_STOP",
            id,
            "terminal=true status=$completionStatus " +
                "reason=$reason observer_state=stopped duration_ms=${elapsed() - startedAt} " +
                "open_count=${current.openCount} close_count=${current.closeCount} " +
                "resources_released=${receiverReleased && callbackReleased} route=${platform.expectedRoute()}",
        )
    }

    fun clear() {
        announcements.clear()
        val current = state.value
        mutableState.value = current.copy(history = emptyList(), openCount = 0, closeCount = 0)
        if (current.running && current.id != null) {
            log("EXTERNAL_HISTORY_CLEARED", current.id, "observer_state=observing")
        }
    }

    private fun accept(
        id: String,
        raw: RawAnnouncement,
    ) {
        val current = state.value
        if (!current.running || current.id != id) return
        val event = announcements.accept(raw)
        onAnnouncement(event)
        val note = ObservationNote(receivedAtMs = event.receivedAtMs, announcement = event)
        mutableState.value = current.copy(
            openCount = current.openCount + if (event.action == AnnouncementAction.OPEN) 1 else 0,
            closeCount = current.closeCount + if (event.action == AnnouncementAction.CLOSE) 1 else 0,
            history = (current.history + note).takeLast(historyLimit),
        )
        val category = when (event.result) {
            AnnouncementResult.OPENED -> "EXTERNAL_SESSION_OPEN"
            AnnouncementResult.CLOSED -> "EXTERNAL_SESSION_CLOSE"
            AnnouncementResult.DUPLICATE -> "EXTERNAL_SESSION_DUPLICATE"
            else -> "EXTERNAL_SESSION_INVALID"
        }
        log(
            category,
            id,
            "observer_state=observing action=${event.action.intentAction} delivery=${event.delivery} " +
                "received_at_ms=${event.receivedAtMs} session_id=${event.sessionId ?: "-"} " +
                "reported_package=${event.reportedPackage ?: "-"} content_type=${event.contentType ?: "-"} " +
                "sender_package=${event.senderPackage ?: "-"} sender_uid=${event.senderUid ?: "-"} " +
                "identity=${event.identity} result=${event.result}",
        )
    }

    private fun updatePlayback(
        id: String,
        source: String,
        snapshot: List<PlaybackAttributes>,
    ) {
        val current = state.value
        if (!current.running || current.id != id) return
        val received = clock()
        val sample = snapshot.take(32)
        mutableState.value = current.copy(
            snapshot = sample,
            history = (
                current.history + ObservationNote(
                    receivedAtMs = received,
                    playbackSource = source,
                    playbackCount = snapshot.size,
                )
            ).takeLast(historyLimit),
        )
        log(
            "EXTERNAL_PLAYBACK_CHANGED",
            id,
            "observer_state=observing source=$source received_at_ms=$received active_count=${snapshot.size} " +
                "attributes=[${sample.joinToString(",") { "${it.usage}:${it.contentType}:${it.flags}" }}] " +
                "route=${platform.expectedRoute()}",
        )
    }

    private fun registration(
        handle: AutoCloseable?,
    ): ObservationRegistration {
        return if (handle == null) ObservationRegistration.UNAVAILABLE else ObservationRegistration.REGISTERED
    }

    private inline fun register(
        label: String,
        id: String,
        action: () -> AutoCloseable,
    ): AutoCloseable? {
        return try {
            action()
        } catch (error: RuntimeException) {
            report(id = id, operation = label, error = error)
            null
        }
    }

    private fun release(
        id: String,
        label: String,
        handle: AutoCloseable?,
    ): Boolean {
        return try {
            handle?.close()
            true
        } catch (error: Exception) {
            report(id = id, operation = "unregister_$label", error = error)
            false
        }
    }

    private fun report(
        id: String,
        operation: String,
        error: Exception,
    ) {
        mutableState.value = state.value.copy(error = "$operation unavailable (${error.javaClass.simpleName})")
        log("EXTERNAL_OBSERVER_ERROR", id, "operation=$operation exception=${error.javaClass.simpleName}")
    }
}
