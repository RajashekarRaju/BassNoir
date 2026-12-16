package com.developersbreach.bassnoir.audio.engine

import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.util.Log
import com.developersbreach.bassnoir.audio.AUDIO_PROBE_TAG
import com.developersbreach.bassnoir.audio.diagNumber
import kotlin.math.abs

private const val GAIN_TOLERANCE_DB = 0.05f
private const val CUTOFF_TOLERANCE_HZ = 0.5f
private const val LIMITER_TIME_TOLERANCE_MS = 0.1f
private const val LIMITER_RATIO_TOLERANCE = 0.05f

internal fun ReferenceDynamicsProfile.initialConfig(): DynamicsProcessing.Config {
    return DynamicsProcessing.Config
        .Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            1,
            true,
            preEqBands.size,
            false,
            0,
            false,
            0,
            limiter.inUse,
        ).setPreEqAllChannelsTo(preEq(0))
        .setInputGainAllChannelsTo(0f)
        .setLimiterAllChannelsTo(limiter.stage(enabled = false))
        .build()
}

internal fun ReferenceDynamicsProfile.preEq(
    depth: Int,
): DynamicsProcessing.Eq {
    return DynamicsProcessing
        .Eq(true, depth > 0, preEqBands.size)
        .apply {
            preEqBands.forEachIndexed { index, band ->
                setBand(index, DynamicsProcessing.EqBand(true, band.cutoffHz, gainDb(band, depth)))
            }
        }
}

internal fun DynamicsLimiterProfile.stage(
    enabled: Boolean,
): DynamicsProcessing.Limiter {
    return DynamicsProcessing.Limiter(inUse, enabled, linkGroup, attackMs, releaseMs, ratio, thresholdDb, postGainDb)
}

internal class ReferenceDynamicsEffect(
    private val effect: DynamicsProcessing,
    private val sessionId: Int,
    private val profile: ReferenceDynamicsProfile,
    private val reportEvent: ((String, Int, () -> String) -> Unit)?,
    onChanged: (Boolean) -> Unit,
    private val experimentalInputGain: ((Int) -> Float)? = null,
) : ProbeEffect {

    private data class OriginalSettings(
        val enabled: Boolean,
        val channels: List<DynamicsProcessing.Channel>,
    )

    private var original: OriginalSettings? = null
    private var appliedDepth: Int? = null
    private var lastReading: EffectReading? = null
    private var lastValidatedDepth: Int? = null

    init {
        effect.setControlStatusListener { _, controlling ->
            if (!controlling) forgetRestoreState()
            Log.i(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId control=$controlling")
            reportEvent?.invoke("STATE_CHANGE", sessionId) { "source=effect_listener control=$controlling" }
            onChanged(!controlling)
        }
        effect.setEnableStatusListener { _, enabled ->
            Log.i(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId enabled=$enabled")
            reportEvent?.invoke("STATE_CHANGE", sessionId) { "source=effect_listener enabled=$enabled" }
            onChanged(!enabled)
        }
    }

    override fun read(): EffectReading {
        val depth = appliedDepth
        val limiterRequested = profile.limiter.inUse && original?.channels?.all { it.limiter.isInUse } == true
        val controllable = effect.hasControl()
        if (!controllable) forgetRestoreState()
        val enabled = effect.getEnabled()
        val nativeChannels = readChannels()
        val channels = nativeChannels.map { it.toReading() }
        val differences = if (depth != null && reportEvent != null) {
            nativeChannels.map {
                validateChannel(
                    channel = it,
                    depth = depth,
                    limiterRequested = limiterRequested,
                    enabled = enabled,
                    controllable = controllable,
                )
            }
        } else {
            null
        }
        val requested = depth?.takeIf { reportEvent != null }?.let {
            val boosting = it > 0
            "input_gain_db=${diagNumber(value = requestedInputGain(depth = depth))} pre_eq=$boosting " +
                "mbc=false post_eq=false requested_hz_gain_db=${requestedGains(depth = it)} " +
                if (limiterRequested) {
                    profile.limiter
                        .stage(boosting)
                        .diagSettings()
                } else {
                    "limiter=unused"
                }
        }
        val actual = if (reportEvent != null) nativeChannels.map { it.diagSettings() } else emptyList()
        val reading = EffectReading(
            enabled = enabled,
            controllable = controllable,
            adjustable = true,
            dynamics = DynamicsReading(
                channels = channels,
                discrepancies = differences,
                requestedDiagnostics = requested,
                actualDiagnostics = actual,
            ),
        )
        if (reading != lastReading || depth != lastValidatedDepth) {
            nativeChannels.indices.forEach { index ->
                reportEvent?.invoke("EFFECT_READBACK", sessionId) {
                    val channelDifferences = differences?.get(index)
                    "channel=$index channel_count=${channels.size} enabled=$enabled control=$controllable " +
                        "applied_depth=${depth ?: "-"} " +
                        "validation=${if (channelDifferences == null) {
                            "not_applied"
                        } else if (channelDifferences.isEmpty()) {
                            "match"
                        } else {
                            "mismatch"
                        }} " +
                        "limiter_validation=${if (limiterRequested) "requested" else "unavailable_or_disabled"} " +
                        "discrepancies_field_expected_actual=[${channelDifferences.orEmpty().joinToString(",")}] " +
                        "requested_hz_gain_db=${depth?.let(::requestedGains) ?: "-"} " +
                        actual[index]
                }
            }
            lastReading = reading
            lastValidatedDepth = depth
        }
        if (depth != null && controllable && enabled) {
            check(channels.size == original?.channels?.size && channels.all { it == channels.first() }) {
                "DynamicsProcessing channel settings are inconsistent."
            }
            val channel = channels.first()
            check(channel.preEqEnabled == (depth > 0) && !channel.compressionEnabled && !channel.postEqEnabled) {
                "Android did not confirm the requested DynamicsProcessing stages."
            }
            if (depth == 0) {
                check(
                    channel.inputGainDb == 0f && !channel.limiterEnabled && channel.preEqBands.all { it.gainDb == 0f },
                ) {
                    "Android did not confirm a neutral Depth 0 profile."
                }
            }
        }
        return reading
    }

    override fun enable(
        depth: Int,
    ) {
        check(effect.hasControl()) { "DynamicsProcessing control was lost." }
        val channels = readChannels()
        check(channels.all { it.preEq.isInUse && it.preEq.bandCount == profile.preEqBands.size }) {
            "DynamicsProcessing did not provide the requested Pre-EQ bands."
        }
        val saved = OriginalSettings(effect.getEnabled(), channels)
        original = saved
        if (saved.enabled) {
            Log.w(
                AUDIO_PROBE_TAG,
                "DynamicsProcessing session=$sessionId was enabled on attach; " +
                    "only the constructor-initialized settings can be restored",
            )
        }
        if (profile.limiter.inUse && channels.any { !it.limiter.isInUse }) {
            Log.i(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId limiter skipped because a channel lacks it")
        }
        setDepth(depth = depth)
        if (!saved.enabled) {
            setEnabled(enabled = true)
        }
        val enabled = effect.getEnabled()
        val controllable = effect.hasControl()
        reportEvent?.invoke("EFFECT_READBACK", sessionId) {
            "action=verify_enable expected_enabled=true expected_control=true enabled=$enabled control=$controllable " +
                "validation=${if (enabled && controllable) "match" else "mismatch"}"
        }
        check(enabled && controllable) {
            "Android did not confirm DynamicsProcessing enabled state and control."
        }
    }

    override fun setDepth(
        depth: Int,
    ) {
        check(effect.hasControl()) { "DynamicsProcessing control was lost." }
        val saved = checkNotNull(original) { "DynamicsProcessing has no saved configuration." }
        check(effect.channelCount == saved.channels.size) {
            "DynamicsProcessing channel count changed. Reattach to apply the profile."
        }
        val boosting = depth > 0
        val previousDepth = appliedDepth
        val stagesChanged = previousDepth == null || (previousDepth > 0) != boosting
        val limiter = profile.limiter
        val useLimiter = limiter.inUse && saved.channels.all { it.limiter.isInUse }
        val preEq = profile.preEq(depth)
        try {
            if (experimentalInputGain != null) {
                applyDepthGainTransition(
                    channels = saved.channels.size,
                    previousDepth = previousDepth,
                    depth = depth,
                    inputGain = experimentalInputGain,
                    writeInput = { channel, gain ->
                        check(effect.hasControl())
                        effect.setInputGainbyChannel(channel, gain)
                        check(abs(effect.getInputGainByChannelIndex(channel) - gain) <= GAIN_TOLERANCE_DB)
                    },
                    writeEq = { channel, requested ->
                        check(effect.hasControl())
                        effect.setPreEqByChannelIndex(channel, profile.preEq(requested))
                    },
                    writeLimiter = { channel, active ->
                        check(effect.hasControl())
                        if (useLimiter) {
                            effect.setLimiterByChannelIndex(channel, limiter.stage(active))
                        }
                    },
                    verifyPhase = { phase ->
                        readChannels().forEachIndexed { channel, native ->
                            reportEvent?.invoke("EFFECT_TRANSITION", sessionId) {
                                "phase=$phase channel=$channel requested_depth=$depth ${native.diagSettings()}"
                            }
                        }
                    },
                )
            } else {
                for (channel in saved.channels.indices) {
                    check(effect.hasControl()) { "DynamicsProcessing control was lost." }
                    if (stagesChanged) {
                        effect.setInputGainbyChannel(channel, requestedInputGain(depth = depth))
                        effect.setPreEqByChannelIndex(channel, preEq)
                        if (useLimiter) {
                            effect.setLimiterByChannelIndex(channel, limiter.stage(enabled = boosting))
                        }
                    } else {
                        profile.preEqBands.forEachIndexed { index, band ->
                            if (band.gainFraction != 0f) {
                                effect.setPreEqBandByChannelIndex(channel, index, preEq.getBand(index))
                            }
                        }
                    }
                }
            }
            appliedDepth = depth
            reportEvent?.invoke("EFFECT_CONFIG", sessionId) {
                "action=parameters_written requested_depth=$depth channels=${saved.channels.size} " +
                    "input_gain_db=${diagNumber(value = requestedInputGain(depth = depth))} " +
                    "pre_eq=$boosting mbc=false post_eq=false full_stage_write=$stagesChanged " +
                    "requested_hz_gain_db=${requestedGains(depth = depth)} " +
                    (
                        if (useLimiter) {
                            limiter
                                .stage(boosting)
                                .diagSettings()
                        } else {
                            "limiter=unused"
                        }
                    )
            }
        } catch (error: RuntimeException) {
            Log.w(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId failed at depth=$depth", error)
            reportEvent?.invoke("ERROR", sessionId) {
                "operation=effect_set_depth requested_depth=$depth detail=\"${error.message}\""
            }
            throw error
        }
    }

    override fun close() {
        closeAndVerifyRestoration()
    }

    override fun closeAndVerifyRestoration(): Boolean {
        try {
            effect.setControlStatusListener(null)
            effect.setEnableStatusListener(null)
            val saved = original
            if (saved != null && effect.hasControl()) {
                restore(saved = saved)
                return true
            }
            if (saved != null) {
                forgetRestoreState()
            }
            return false
        } catch (error: RuntimeException) {
            Log.w(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId cleanup failed", error)
            reportEvent?.invoke("ERROR", sessionId) { "operation=effect_cleanup detail=\"${error.message}\"" }
            throw error
        } finally {
            effect.release()
            Log.i(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId released")
            reportEvent?.invoke("RESOURCE_RELEASE", sessionId) { "resource=dynamics_processing action=released" }
        }
    }

    private fun readChannels(): List<DynamicsProcessing.Channel> {
        val count = effect.channelCount
        check(count > 0) {
            "DynamicsProcessing reported no available channels."
        }
        return List(size = count) {
            effect.getChannelByChannelIndex(it)
        }
    }

    private fun requestedInputGain(
        depth: Int,
    ): Float {
        return experimentalInputGain?.invoke(depth.coerceIn(0, 100)) ?: if (depth > 0) profile.inputGainDb else 0f
    }

    private fun requestedGains(
        depth: Int,
    ): String {
        return profile.preEqBands.joinToString(",", prefix = "[", postfix = "]") {
            "${diagNumber(value = it.cutoffHz)}:${diagNumber(value = profile.gainDb(it, depth))}"
        }
    }

    private fun validateChannel(
        channel: DynamicsProcessing.Channel,
        depth: Int,
        limiterRequested: Boolean,
        enabled: Boolean,
        controllable: Boolean,
    ): List<String> {
        return buildList {
            fun exact(
                field: String,
                expected: Any,
                actual: Any,
            ) {
                if (expected != actual) {
                    add("$field:$expected:$actual")
                }
            }

            fun near(
                field: String,
                expected: Float,
                actual: Float,
                tolerance: Float,
            ) {
                if (!actual.isFinite() || abs(expected - actual) > tolerance) {
                    add("$field:${diagNumber(value = expected)}:${diagNumber(value = actual)}")
                }
            }

            val boosting = depth > 0
            exact("enabled", true, enabled)
            exact("control", true, controllable)
            near("input_gain_db", requestedInputGain(depth = depth), channel.inputGain, GAIN_TOLERANCE_DB)
            val preEq = channel.preEq
            exact("pre_eq_in_use", true, preEq.isInUse)
            exact("pre_eq_enabled", boosting, preEq.isEnabled)
            exact("pre_eq_band_count", profile.preEqBands.size, preEq.bandCount)
            for (index in 0 until minOf(preEq.bandCount, profile.preEqBands.size)) {
                val requested = profile.preEqBands[index]
                val actual = preEq.getBand(index)
                exact("band_${index}_enabled", true, actual.isEnabled)
                near("band_${index}_cutoff_hz", requested.cutoffHz, actual.cutoffFrequency, CUTOFF_TOLERANCE_HZ)
                near("band_${index}_gain_db", profile.gainDb(requested, depth), actual.gain, GAIN_TOLERANCE_DB)
            }
            val limiter = channel.limiter
            if (limiterRequested) {
                val requested = profile.limiter
                exact("limiter_in_use", true, limiter.isInUse)
                exact("limiter_enabled", boosting, limiter.isEnabled)
                exact("limiter_link_group", requested.linkGroup, limiter.linkGroup)
                near("limiter_threshold_db", requested.thresholdDb, limiter.threshold, GAIN_TOLERANCE_DB)
                near("limiter_post_gain_db", requested.postGainDb, limiter.postGain, GAIN_TOLERANCE_DB)
                near("limiter_ratio", requested.ratio, limiter.ratio, LIMITER_RATIO_TOLERANCE)
                near("limiter_attack_ms", requested.attackMs, limiter.attackTime, LIMITER_TIME_TOLERANCE_MS)
                near("limiter_release_ms", requested.releaseMs, limiter.releaseTime, LIMITER_TIME_TOLERANCE_MS)
            } else {
                exact("limiter_active", false, limiter.isInUse && limiter.isEnabled)
            }
        }
    }

    private fun restore(
        saved: OriginalSettings,
    ) {
        try {
            if (!saved.enabled && effect.getEnabled()) {
                setEnabled(enabled = false)
            }
        } finally {
            if (effect.hasControl()) {
                restoreChannels(saved = saved.channels)
            }
        }
        val actualChannels = readChannels()
        check(
            effect.getEnabled() == saved.enabled && actualChannels.size == saved.channels.size &&
                actualChannels.zip(saved.channels).all { (actual, original) ->
                    actual.toReading() == original.toReading() &&
                        actual.preEq.isInUse == original.preEq.isInUse &&
                        actual.limiter.matchesSettings(original.limiter)
                } && effect.hasControl(),
        ) { "DynamicsProcessing settings did not match the saved configuration after restore." }
        Log.i(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId post-attachment settings restored")
        reportEvent?.invoke("RESOURCE_RELEASE", sessionId) {
            "resource=dynamics_processing action=restore_post_attachment_settings channels=${saved.channels.size}"
        }
    }

    private fun restoreChannels(
        saved: List<DynamicsProcessing.Channel>,
    ) {
        val count = effect.channelCount
        for (index in 0 until minOf(count, saved.size)) {
            check(effect.hasControl()) { "DynamicsProcessing control was lost during restoration." }
            val channel = saved[index]
            effect.setInputGainbyChannel(index, channel.inputGain)
            effect.setPreEqByChannelIndex(index, channel.preEq)
            if (channel.limiter.isInUse) {
                effect.setLimiterByChannelIndex(index, channel.limiter)
            }
        }
        check(count == saved.size) { "DynamicsProcessing channel count changed during restoration." }
    }

    private fun forgetRestoreState() {
        if (original != null) {
            original = null
            appliedDepth = null
            Log.w(AUDIO_PROBE_TAG, "DynamicsProcessing session=$sessionId restoration relinquished after control loss")
            reportEvent?.invoke("RESOURCE_RELEASE", sessionId) {
                "resource=dynamics_processing action=skip_restore reason=lost_control"
            }
        }
    }

    private fun setEnabled(
        enabled: Boolean,
    ) {
        val result = effect.setEnabled(enabled)
        reportEvent?.invoke("EFFECT_CONFIG", sessionId) {
            "api=setEnabled requested_enabled=$enabled result=$result"
        }
        check(result == AudioEffect.SUCCESS) { "DynamicsProcessing setEnabled($enabled) returned $result." }
    }
}

private fun DynamicsProcessing.Channel.diagSettings(): String {
    return "input_gain_db=${diagNumber(value = inputGain)} pre_eq=${preEq.isInUse}:${preEq.isEnabled} " +
        "mbc=${mbc.isInUse}:${mbc.isEnabled} post_eq=${postEq.isInUse}:${postEq.isEnabled} " +
        (0 until preEq.bandCount).joinToString(",", prefix = "readback_hz_configured_db_enabled=[", postfix = "] ") {
            val band = preEq.getBand(it)
            "${diagNumber(value = band.cutoffFrequency)}:${diagNumber(value = band.gain)}:${band.isEnabled}"
        } + limiter.diagSettings()
}

private fun DynamicsProcessing.Limiter.diagSettings(): String {
    return "limiter_in_use=$isInUse limiter_enabled=$isEnabled limiter_link_group=$linkGroup " +
        "limiter_configured_threshold_db=${diagNumber(
            value = threshold,
        )} limiter_configured_ratio=${diagNumber(value = ratio)} " +
        "limiter_configured_attack_ms=${diagNumber(value = attackTime)} limiter_configured_release_ms=${diagNumber(
            value = releaseTime,
        )} " +
        "limiter_configured_post_gain_db=${diagNumber(value = postGain)}"
}

private fun DynamicsProcessing.Limiter.matchesSettings(
    saved: DynamicsProcessing.Limiter,
): Boolean {
    if (isInUse != saved.isInUse) return false
    return !isInUse || (
        isEnabled == saved.isEnabled && linkGroup == saved.linkGroup &&
            threshold == saved.threshold && ratio == saved.ratio && attackTime == saved.attackTime &&
            releaseTime == saved.releaseTime && postGain == saved.postGain
    )
}

private fun DynamicsProcessing.Channel.toReading(): DynamicsChannelReading {
    return DynamicsChannelReading(
        inputGainDb = inputGain,
        preEqEnabled = preEq.isInUse && preEq.isEnabled,
        compressionEnabled = mbc.isInUse && mbc.isEnabled,
        postEqEnabled = postEq.isInUse && postEq.isEnabled,
        limiterEnabled = limiter.isInUse && limiter.isEnabled,
        preEqBands = List(preEq.bandCount) { index ->
            val band = preEq.getBand(index)
            DynamicsBandReading(cutoffHz = band.cutoffFrequency, gainDb = band.gain, enabled = band.isEnabled)
        },
    )
}
