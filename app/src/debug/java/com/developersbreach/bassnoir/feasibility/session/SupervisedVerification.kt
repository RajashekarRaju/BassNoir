package com.developersbreach.bassnoir.feasibility.session

/** Cleanup checks the global empty inventory even before a target session has been armed. */
internal fun acceptsVerifiedSession(
    phase: String,
    session: Int,
): Boolean {
    return when (phase) {
        "cleanup" -> session >= 0
        "preflight", "active" -> session > 0
        else -> false
    }
}
