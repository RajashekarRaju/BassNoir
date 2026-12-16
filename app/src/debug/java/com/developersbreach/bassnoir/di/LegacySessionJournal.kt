package com.developersbreach.bassnoir.di

import java.io.File
import java.io.IOException

/** One-time import of the former supervised trial's uncertainty, never its authorization. */
internal fun legacySessionJournal(
    files: File,
): File {
    val current = File(files, "audio-session-uncertain")
    val legacy = File(files, "spotify-home/uncertain")
    if (!legacy.exists()) return current
    // Conflicting records or unreadable input remain blocked rather than losing evidence.
    if (current.exists()) return legacy
    return try {
        val id = legacy.readText().trim().toIntOrNull()
        if (id == null || id <= 0) return legacy
        current.writeText("$id|com.spotify.music")
        if (legacy.delete()) current else legacy
    } catch (_: IOException) {
        legacy
    }
}
