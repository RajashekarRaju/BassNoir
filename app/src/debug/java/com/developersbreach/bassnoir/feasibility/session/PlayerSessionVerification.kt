package com.developersbreach.bassnoir.feasibility.session

import android.content.Context
import android.os.SystemClock

/** Player claims are compatibility hints, not independently verified native ownership. */
internal class PlayerSessionVerification(
    context: Context,
) {

    private val claims = PlayerSessionClaims()
    private val platform = AndroidExternalSessionPlatform(context = context)

    // Process-owned registration. No session or activation authority is persisted.
    @Suppress("unused")
    private val registration = platform.registerAnnouncements { raw ->
        claims.accept(raw, SystemClock.elapsedRealtime())
    }

    fun verify(
        phase: String,
        target: Int,
    ): Int? {
        return claims.verify(phase, target, platform.playbackSnapshot().size, SystemClock.elapsedRealtime())
    }
}
