package com.developersbreach.bassnoir.feasibility.provenance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.developersbreach.bassnoir.feasibility.session.AnnouncementHistory
import com.developersbreach.bassnoir.feasibility.session.readAnnouncement
import java.util.UUID

class PanelProbeReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        recordProbeBroadcast(intent, "manifest", history)
    }

    private companion object {
        val history = AnnouncementHistory()
    }
}

internal fun BroadcastReceiver.recordProbeBroadcast(
    intent: Intent,
    path: String,
    history: AnnouncementHistory,
) {
    val trace = intent.probeTrace() ?: return
    val raw = readAnnouncement(intent) ?: return
    val result = history.accept(raw)
    val sequence = intent.getIntExtra(SEQUENCE, -1)
    val sentAt = intent.getLongExtra(SENT_AT, -1)
    // This timestamp is supplied by the fixture. It is diagnostic data, not a freshness guarantee.
    val claimedAge = if (sentAt >= 0) SystemClock.elapsedRealtime() - sentAt else null
    Log.i(
        PROVENANCE_TAG,
        "broadcast=$path trace=$trace seq=$sequence action=${result.action} " +
            "delivery=${result.delivery} session=${result.sessionId ?: "-"} session_type=${raw.session.probeType()} " +
            "claimed_package=${result.reportedPackage ?: "-"} sender_package=${result.senderPackage ?: "-"} " +
            "sender_uid=${result.senderUid ?: "-"} identity=${result.identity} result=${result.result} " +
            "claimed_age_ms=${claimedAge ?: "-"}",
    )
}

internal fun Intent.probeTrace(): String? {
    return runCatching {
        getStringExtra(TRACE)?.takeIf { it.length == 36 }?.let {
            UUID
                .fromString(it)
                .toString()
        }
    }.getOrNull()
}

internal fun String?.safePackage(): String {
    return this?.takeIf { it.length in 1..255 && it.all { ch -> ch.isLetterOrDigit() || ch == '.' || ch == '_' } }
        ?: "-"
}

internal fun Any?.probeType(): String {
    return when (this) {
        null -> "missing"
        is Int -> "int"
        is String -> "string"
        else -> "other"
    }
}
