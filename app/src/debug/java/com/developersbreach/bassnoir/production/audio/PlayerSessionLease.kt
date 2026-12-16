package com.developersbreach.bassnoir.production.audio

/** Documented player protocol, not authenticated native ownership. No activation is persisted. */
internal class PlayerSessionLease {

    private val sessions = linkedMapOf<Int, String>()
    private val conflicts = mutableSetOf<Int>()
    private var revision = 0L
    private var armedRevision = -1L
    private var armedSession: Int? = null

    fun opened(
        id: Int,
        owner: String,
    ) {
        if (!valid(id = id, owner = owner)) return
        val previous = sessions[id]
        if (previous != null && previous != owner) {
            conflicts.add(id)
            revision++
        } else if (previous == null && sessions.size < 64) {
            sessions[id] = owner
            revision++
        }
    }

    fun closed(
        id: Int,
        owner: String,
    ): Boolean {
        if (!valid(id = id, owner = owner) || sessions[id]?.let { it != owner } == true) return false
        sessions.remove(id)
        conflicts.remove(id)
        revision++
        return true
    }

    fun arm(
        playbackCount: Int,
    ): Int? {
        val candidate = sessions.keys.singleOrNull()
        if (candidate == null || conflicts.isNotEmpty() || playbackCount != 1) return null
        armedSession = candidate
        armedRevision = revision
        return candidate
    }

    fun soleSession(): Int? {
        return sessions.keys.singleOrNull().takeIf { conflicts.isEmpty() }
    }

    fun owner(
        id: Int,
    ): String? {
        return sessions[id]
    }

    fun current(
        playbackCount: Int,
    ): Boolean {
        return armedSession != null && sessions.keys.singleOrNull() == armedSession &&
            armedRevision == revision && conflicts.isEmpty() && playbackCount == 1
    }

    private fun valid(
        id: Int,
        owner: String,
    ): Boolean {
        return id > 0 && owner.length in 3..255 &&
            owner.matches(Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+"))
    }
}
