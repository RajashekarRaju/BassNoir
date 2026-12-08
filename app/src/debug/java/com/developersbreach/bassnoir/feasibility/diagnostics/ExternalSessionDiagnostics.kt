package com.developersbreach.bassnoir.feasibility.diagnostics

import android.util.Log

internal fun logExternalSessionEvent(
    event: String,
    observationId: String,
    details: String,
) {
    Log.d(BASS_DIAG_TAG, "event=$event ts_ms=${System.currentTimeMillis()} observation_id=$observationId $details")
}
