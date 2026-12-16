package com.developersbreach.bassnoir.production.audio

/** Recovery based on the approved cooperating-player protocol, never a native inventory claim. */
internal object SessionRecovery {

    fun replaced(
        record: String?,
        nextSession: Int,
        owner: String,
    ): Boolean {
        val parts = record?.split('|') ?: return false
        if (parts.size != 2 || nextSession <= 0 || owner != parts[1]) return false
        val previous = parts[0].toIntOrNull() ?: return false
        return previous > 0 && nextSession != previous
    }
}
