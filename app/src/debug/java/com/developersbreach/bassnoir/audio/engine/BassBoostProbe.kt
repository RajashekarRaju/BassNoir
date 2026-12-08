package com.developersbreach.bassnoir.audio.engine

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost

internal fun bassBoostStrength(
    depth: Int,
): Short {
    return (depth * 10).toShort()
}

internal class BassBoostProbe(
    private val effect: BassBoost,
    onChanged: (Boolean) -> Unit,
) : ProbeEffect {

    private var originalEnabled: Boolean? = null
    private var originalStrength: Short? = null

    init {
        effect.setControlStatusListener { _, hasControl ->
            if (!hasControl) {
                originalEnabled = null
                originalStrength = null
            }
            onChanged(!hasControl)
        }
        effect.setEnableStatusListener { _, enabled ->
            onChanged(!enabled)
        }
    }

    override fun read(): EffectReading {
        val enabled = effect.getEnabled()
        val controllable = effect.hasControl()
        val adjustable = effect.getStrengthSupported()
        return EffectReading(
            enabled = enabled,
            controllable = controllable,
            adjustable = adjustable,
            roundedStrength = if (enabled && controllable && adjustable) {
                effect.getRoundedStrength().toInt()
            } else {
                null
            },
        )
    }

    override fun enable(
        depth: Int,
    ) {
        check(effect.hasControl()) { "BassBoost control was lost." }
        originalEnabled = effect.getEnabled()
        if (effect.getStrengthSupported()) {
            setDepth(depth = depth)
        }
        setEnabled(enabled = true)
        check(effect.getEnabled() && effect.hasControl()) {
            "Android did not confirm enabled state and control."
        }
    }

    override fun setDepth(
        depth: Int,
    ) {
        check(effect.hasControl()) { "BassBoost control was lost." }
        if (originalStrength == null) originalStrength = effect.getRoundedStrength()
        effect.setStrength(bassBoostStrength(depth = depth))
    }

    override fun close() {
        try {
            effect.setControlStatusListener(null)
            effect.setEnableStatusListener(null)
            // External and global sessions may have had another client using this engine.
            if (effect.hasControl()) {
                try {
                    originalStrength?.let {
                        effect.setStrength(it)
                    }
                } finally {
                    originalEnabled?.let {
                        if (effect.getEnabled() != it) {
                            setEnabled(enabled = it)
                        }
                    }
                }
            }
        } finally {
            effect.release()
        }
    }

    private fun setEnabled(
        enabled: Boolean,
    ) {
        val result = effect.setEnabled(enabled)
        check(result == AudioEffect.SUCCESS) { "BassBoost setEnabled($enabled) returned $result." }
    }
}
