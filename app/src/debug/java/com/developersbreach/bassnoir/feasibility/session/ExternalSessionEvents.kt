package com.developersbreach.bassnoir.feasibility.session

import android.media.audiofx.AudioEffect

internal enum class AnnouncementAction(
    val intentAction: String,
) {
    OPEN(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION),
    CLOSE(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION),
}

internal enum class AnnouncementDelivery {
    IMPLICIT,
    PACKAGE_TARGETED,
    EXPLICIT_COMPONENT,
}

internal enum class SenderIdentity {
    VERIFIED_MATCH,
    UNAVAILABLE,
    INCONSISTENT,
}

internal enum class AnnouncementResult {
    OPENED,
    CLOSED,
    DUPLICATE,
    UNMATCHED_CLOSE,
    PACKAGE_CONFLICT,
    SENDER_MISMATCH,
    MISSING_SESSION,
    INVALID_SESSION,
    MISSING_PACKAGE,
    INVALID_PACKAGE,
    INVALID_CONTENT,
    UNREADABLE_EXTRAS,
}

internal data class RawAnnouncement(
    val action: AnnouncementAction,
    val delivery: AnnouncementDelivery,
    val receivedAtMs: Long,
    val session: Any?,
    val reportedPackage: Any?,
    val content: Any?,
    val senderPackage: String?,
    val senderUid: Int?,
    val unreadableExtras: Boolean = false,
)

internal data class SessionAnnouncement(
    val action: AnnouncementAction,
    val delivery: AnnouncementDelivery,
    val receivedAtMs: Long,
    val sessionId: Int?,
    val reportedPackage: String?,
    val contentType: Int?,
    val senderPackage: String?,
    val senderUid: Int?,
    val identity: SenderIdentity,
    val result: AnnouncementResult,
)

private val packagePattern = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")

private fun packageLabel(
    value: Any?,
): String? {
    return (value as? String)?.takeIf {
        it.length in 1..255 && packagePattern.matches(it)
    }
}

// A matching sender is evidence about this delivery only. The native session owner is unknown.
internal class AnnouncementHistory(
    private val sessionLimit: Int = 64,
) {

    private data class Seen(
        val packageName: String,
        val lastAction: AnnouncementAction,
    )

    private val sessions = LinkedHashMap<Int, Seen>()

    fun clear() {
        sessions.clear()
    }

    fun accept(
        raw: RawAnnouncement,
    ): SessionAnnouncement {
        val session = raw.session as? Int
        val reported = packageLabel(value = raw.reportedPackage)
        val content = raw.content as? Int
        val sender = packageLabel(value = raw.senderPackage)
        val uid = raw.senderUid?.takeIf { it >= 0 }
        val identity = when {
            sender != null && reported != null && sender != reported -> SenderIdentity.INCONSISTENT
            sender != null && uid != null && sender == reported -> SenderIdentity.VERIFIED_MATCH
            else -> SenderIdentity.UNAVAILABLE
        }
        val result = when {
            raw.unreadableExtras -> AnnouncementResult.UNREADABLE_EXTRAS
            raw.session == null -> AnnouncementResult.MISSING_SESSION
            session == null || session <= 0 -> AnnouncementResult.INVALID_SESSION
            raw.reportedPackage == null -> AnnouncementResult.MISSING_PACKAGE
            reported == null -> AnnouncementResult.INVALID_PACKAGE
            raw.content != null && (content == null || content !in 0..3) -> AnnouncementResult.INVALID_CONTENT
            identity == SenderIdentity.INCONSISTENT -> AnnouncementResult.SENDER_MISMATCH
            else -> apply(action = raw.action, session = session, reported = reported)
        }
        return SessionAnnouncement(
            action = raw.action,
            delivery = raw.delivery,
            receivedAtMs = raw.receivedAtMs,
            sessionId = session,
            reportedPackage = reported,
            contentType = content,
            senderPackage = sender,
            senderUid = uid,
            identity = identity,
            result = result,
        )
    }

    private fun apply(
        action: AnnouncementAction,
        session: Int,
        reported: String,
    ): AnnouncementResult {
        val previous = sessions[session]
        if (previous != null && previous.packageName != reported) return AnnouncementResult.PACKAGE_CONFLICT
        if (previous?.lastAction == action) return AnnouncementResult.DUPLICATE
        if (previous == null && action == AnnouncementAction.CLOSE) return AnnouncementResult.UNMATCHED_CLOSE
        sessions.remove(session)
        sessions[session] = Seen(reported, action)
        if (sessions.size > sessionLimit) {
            sessions.remove(sessions.keys.first())
        }
        return if (action == AnnouncementAction.OPEN) AnnouncementResult.OPENED else AnnouncementResult.CLOSED
    }
}
