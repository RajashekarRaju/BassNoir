package com.developersbreach.bassnoir.feasibility.session

/** Transient, untrusted protocol claims. Never proves native ownership. */
internal class PlayerSessionClaims {

    private val sessions = linkedMapOf<Int, Pair<String, Long>>()
    private val conflicts = mutableSetOf<Int>()
    private var revision = 0L
    private var armedRevision = -1L

    fun accept(
        raw: RawAnnouncement,
        now: Long,
    ) {
        val event = AnnouncementHistory().accept(raw)
        val id = event.sessionId ?: return
        val owner = event.reportedPackage ?: return
        if (id <= 0 || event.identity == SenderIdentity.INCONSISTENT) return
        if (event.result == AnnouncementResult.OPENED) {
            if (sessions[id]?.first != null && sessions[id]?.first != owner) {
                conflicts.add(id)
                revision++
                return
            }
            if (sessions[id] == null && sessions.size >= 64) return
            if (sessions[id] == null) revision++
            sessions[id] = owner to now
        } else if (event.action == AnnouncementAction.CLOSE && sessions[id]?.first == owner) {
            sessions.remove(id)
            revision++
        }
    }

    fun verify(
        phase: String,
        target: Int,
        playbackCount: Int,
        now: Long,
    ): Int? {
        if (phase == "cleanup") return target.takeIf { it >= 0 }
        val candidate = sessions.keys.singleOrNull() ?: return null
        if (conflicts.isNotEmpty() || playbackCount != 1) return null
        return when (phase) {
            "preflight" -> candidate.takeIf { now - sessions.getValue(it).second in 0..300_000 }?.also {
                armedRevision = revision
            }

            "active" -> candidate.takeIf { it == target && armedRevision == revision }

            else -> null
        }
    }
}
