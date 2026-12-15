package com.developersbreach.bassnoir.production.system

import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.domain.RequestRecovery

internal enum class NotificationAccess {
    Allowed,
    Blocked,
    Failed,
}

internal data class StatusNotificationContent(
    val status: PlaybackStatus,
    val depth: Int?,
    val generation: Long,
    val canDisable: Boolean,
)

internal fun PlaybackState.toStatusNotificationContent(
    showDepth: Boolean,
): StatusNotificationContent {
    return StatusNotificationContent(
        status = status,
        depth = requestedDepth.takeIf { showDepth },
        generation = processing.generation,
        canDisable = requestRecovery == RequestRecovery.CanCancel,
    )
}

internal interface StatusNotificationSink {
    fun observe(
        refresh: () -> Unit,
    ): Boolean

    fun access(): NotificationAccess

    fun post(
        content: StatusNotificationContent,
    ): Boolean

    fun cancel(): Boolean

    fun close()
}
