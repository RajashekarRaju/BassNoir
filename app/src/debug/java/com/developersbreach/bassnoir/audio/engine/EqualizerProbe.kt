package com.developersbreach.bassnoir.audio.engine

import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.util.Log
import com.developersbreach.bassnoir.audio.AUDIO_PROBE_TAG

private const val MAX_BASS_GAIN_MILLIBELS = 600
private val BASS_CENTER_FREQUENCIES = 20_000..250_000

internal fun equalizerBassBands(
    centers: List<Int>,
): List<Int> {
    return centers.indices.filter { centers[it] in BASS_CENTER_FREQUENCIES }
}

internal fun equalizerDepthGainMillibels(
    depth: Int,
): Int {
    return depth * MAX_BASS_GAIN_MILLIBELS / 100
}

internal class EqualizerProbe(
    private val effect: Equalizer,
    private val sessionId: Int,
    onChanged: (Boolean) -> Unit,
) : ProbeEffect {

    private class OriginalSettings(
        val enabled: Boolean,
        val properties: Equalizer.Settings,
    ) {

        val lastRequestedLevels: ShortArray = properties.bandLevels.copyOf()
        var bandsChanged = false
        var enableAttempted = false
    }

    private val centers = List(effect.getNumberOfBands().toInt()) {
        effect.getCenterFreq(it.toShort())
    }
    private val gainRange = effect.getBandLevelRange().let { it[0].toInt()..it[1].toInt() }
    private val bassBands = equalizerBassBands(centers = centers)
    private var original: OriginalSettings? = null
    private var lastReading: EffectReading? = null

    init {
        check(!gainRange.isEmpty()) { "Equalizer reported an invalid gain range." }
        Log.i(
            AUDIO_PROBE_TAG,
            "Equalizer session=$sessionId centers_mHz=$centers range_mB=$gainRange bassBands=$bassBands",
        )
        effect.setControlStatusListener { _, controlling ->
            if (!controlling) forgetRestoreState()
            Log.i(AUDIO_PROBE_TAG, "Equalizer session=$sessionId control=$controlling")
            onChanged(!controlling)
        }
        effect.setEnableStatusListener { _, enabled ->
            Log.i(AUDIO_PROBE_TAG, "Equalizer session=$sessionId enabled=$enabled")
            onChanged(!enabled)
        }
    }

    override fun read(): EffectReading {
        val controllable = effect.hasControl()
        if (!controllable) forgetRestoreState()
        val enabled = effect.getEnabled()
        val levels = ShortArray(centers.size) {
            effect.getBandLevel(it.toShort())
        }
        val saved = original
        val reading = EffectReading(
            enabled = enabled,
            controllable = controllable,
            adjustable = canBoost(
                enabled = saved?.enabled ?: enabled,
                previousLevels = saved?.properties?.bandLevels ?: levels,
            ),
            equalizer = EqualizerReading(
                gainRangeMillibels = gainRange,
                bands = centers.mapIndexed { index, center ->
                    EqualizerBandReading(
                        centerMillihertz = center,
                        gainMillibels = levels[index].toInt(),
                        bassBand = index in bassBands,
                    )
                },
            ),
        )
        if (reading != lastReading) {
            Log.d(
                AUDIO_PROBE_TAG,
                "Equalizer session=$sessionId enabled=$enabled control=$controllable " +
                    "adjustable=${reading.adjustable} levels_mB=${levels.contentToString()}",
            )
            lastReading = reading
        }
        return reading
    }

    override fun enable(
        depth: Int,
    ) {
        check(effect.hasControl()) { "Equalizer control was lost." }
        val saved = OriginalSettings(effect.getEnabled(), effect.getProperties())
        check(saved.properties.bandLevels.size == centers.size) {
            "Equalizer band count changed during setup."
        }
        check(canBoost(enabled = saved.enabled, previousLevels = saved.properties.bandLevels)) {
            "No usable bass gain range on this session."
        }
        original = saved

        // A disabled engine can contain a dormant preset. Flatten it before enabling so it
        // doesn't affect the comparison. An already enabled engine keeps its audible baseline.
        if (!saved.enabled) {
            for (index in centers.indices) {
                if (index !in bassBands) {
                    writeBand(saved = saved, index = index, gain = 0)
                }
            }
        }
        setDepth(depth = depth)
        if (!saved.enabled) {
            saved.enableAttempted = true
            setEnabled(enabled = true)
        }
        check(effect.getEnabled() && effect.hasControl()) {
            "Android did not confirm Equalizer enabled state and control."
        }
        Log.i(
            AUDIO_PROBE_TAG,
            "Equalizer session=$sessionId enabled at depth=$depth baseline=${if (saved.enabled) "existing" else "flat"}",
        )
    }

    override fun setDepth(
        depth: Int,
    ) {
        if (!effect.hasControl()) {
            forgetRestoreState()
            error("Equalizer control was lost.")
        }
        val saved = checkNotNull(original) { "Equalizer has no saved baseline." }
        val gain = equalizerDepthGainMillibels(depth = depth)
        try {
            for (index in bassBands) {
                val base = if (saved.enabled) saved.properties.bandLevels[index].toInt() else 0
                if (base in gainRange) {
                    writeBand(saved = saved, index = index, gain = (base + gain).coerceIn(gainRange))
                }
            }
        } catch (error: RuntimeException) {
            Log.w(AUDIO_PROBE_TAG, "Equalizer session=$sessionId failed at depth=$depth", error)
            throw error
        }
    }

    override fun close() {
        try {
            effect.setControlStatusListener(null)
            effect.setEnableStatusListener(null)
            val saved = original
            original = null
            if (saved != null && (saved.bandsChanged || saved.enableAttempted)) {
                if (effect.hasControl()) {
                    restore(saved = saved)
                } else {
                    Log.w(AUDIO_PROBE_TAG, "Equalizer session=$sessionId restoration skipped after control loss")
                }
            }
        } catch (error: RuntimeException) {
            Log.w(AUDIO_PROBE_TAG, "Equalizer session=$sessionId cleanup failed", error)
            throw error
        } finally {
            effect.release()
            Log.i(AUDIO_PROBE_TAG, "Equalizer session=$sessionId released")
        }
    }

    private fun canBoost(
        enabled: Boolean,
        previousLevels: ShortArray,
    ): Boolean {
        return (enabled || 0 in gainRange) &&
            bassBands.any { index ->
                val base = if (enabled) previousLevels[index].toInt() else 0
                base in gainRange && base < gainRange.last
            }
    }

    private fun writeBand(
        saved: OriginalSettings,
        index: Int,
        gain: Int,
    ) {
        val level = gain.toShort()
        if (saved.lastRequestedLevels[index] == level) return
        saved.bandsChanged = true
        effect.setBandLevel(index.toShort(), level)
        saved.lastRequestedLevels[index] = level
    }

    private fun forgetRestoreState() {
        if (original != null) {
            original = null
            Log.w(AUDIO_PROBE_TAG, "Equalizer session=$sessionId restoration relinquished after control loss")
        }
    }

    private fun restore(
        saved: OriginalSettings,
    ) {
        try {
            if (saved.enableAttempted && effect.getEnabled()) {
                setEnabled(enabled = false)
            }
        } finally {
            if (saved.bandsChanged && effect.hasControl()) {
                restoreBands(properties = saved.properties)
            }
        }
        val readback = effect.getProperties()
        check(
            effect.getEnabled() == saved.enabled &&
                readback.curPreset == saved.properties.curPreset &&
                readback.bandLevels.contentEquals(saved.properties.bandLevels),
        ) { "Equalizer settings did not match the saved configuration after restore." }
        Log.i(AUDIO_PROBE_TAG, "Equalizer session=$sessionId original settings restored")
    }

    private fun restoreBands(
        properties: Equalizer.Settings,
    ) {
        try {
            effect.properties = properties
        } catch (error: RuntimeException) {
            if (!effect.hasControl()) throw error
            Log.w(
                AUDIO_PROBE_TAG,
                "Equalizer session=$sessionId bulk restore rejected; checking individual bands",
                error,
            )
        }
        // A vendor implementation may apply a preset without honoring the saved band levels.
        properties.bandLevels.forEachIndexed { index, level ->
            val band = index.toShort()
            if (effect.getBandLevel(band) != level) {
                check(effect.hasControl()) { "Equalizer control was lost during restoration." }
                effect.setBandLevel(band, level)
            }
        }
    }

    private fun setEnabled(
        enabled: Boolean,
    ) {
        val result = effect.setEnabled(enabled)
        check(result == AudioEffect.SUCCESS) { "Equalizer setEnabled($enabled) returned $result." }
    }
}
