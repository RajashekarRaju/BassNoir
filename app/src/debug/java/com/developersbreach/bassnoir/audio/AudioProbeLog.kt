package com.developersbreach.bassnoir.audio

import java.util.Locale

internal const val AUDIO_PROBE_TAG = "BassNoirProbe"

internal fun diagNumber(
    value: Number?,
): String {
    return value?.let {
        String.format(Locale.ROOT, "%.3f", it.toDouble())
    } ?: "-"
}
