package com.developersbreach.bassnoir.ownership

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.util.Log
import java.util.UUID

internal const val FIXTURE_PACKAGE = "com.developersbreach.bassnoir.sessionfixture"
internal const val CONTROLLER_PACKAGE = "com.developersbreach.bassnoir"
internal const val OWNERSHIP_AUTHORITY = "$FIXTURE_PACKAGE.ownership"
internal const val MIN_PRIORITY = Int.MIN_VALUE
internal const val FIXTURE_PRIORITY = 0
internal const val OWNERSHIP_TAG = "BassNoirOwnership"

internal enum class Engine {
    DP,
    BASS,
    EQ,
    ;

    fun construct(
        priority: Int,
        session: Int,
        dynamicsConfig: DynamicsProcessing.Config?,
    ): AudioEffect {
        require(session > 0)
        return when (this) {
            DP -> DynamicsProcessing(priority, session, dynamicsConfig)
            BASS -> BassBoost(priority, session)
            EQ -> Equalizer(priority, session)
        }
    }
}

internal enum class OwnershipCase(
    val controller: Engine,
    val sentinel: Engine? = null,
    val sentinelPriority: Int = FIXTURE_PRIORITY,
    val sentinelEnabled: Boolean = false,
    val lateSentinel: Boolean = false,
    val nullConfiguration: Boolean = false,
) {
    A_DP(Engine.DP),
    A_BASS(Engine.BASS),
    A_EQ(Engine.EQ),
    B_DP(Engine.DP, Engine.DP, sentinelEnabled = true),
    B_BASS(Engine.BASS, Engine.BASS, sentinelEnabled = true),
    B_EQ(Engine.EQ, Engine.EQ, sentinelEnabled = true),
    C_DP(Engine.DP, Engine.DP, MIN_PRIORITY),
    C_BASS(Engine.BASS, Engine.BASS, MIN_PRIORITY),
    C_EQ(Engine.EQ, Engine.EQ, MIN_PRIORITY),
    C_DP_ENABLED(Engine.DP, Engine.DP, MIN_PRIORITY, sentinelEnabled = true),
    D_DP_ON_BASS(Engine.DP, Engine.BASS, sentinelEnabled = true),
    D_DP_ON_EQ(Engine.DP, Engine.EQ, sentinelEnabled = true),
    D_BASS_ON_DP(Engine.BASS, Engine.DP, sentinelEnabled = true),
    D_EQ_ON_DP(Engine.EQ, Engine.DP, sentinelEnabled = true),
    D_BASS_ON_EQ(Engine.BASS, Engine.EQ, sentinelEnabled = true),
    D_EQ_ON_BASS(Engine.EQ, Engine.BASS, sentinelEnabled = true),
    E_DP(Engine.DP, Engine.DP, lateSentinel = true),
    E_BASS(Engine.BASS, Engine.BASS, lateSentinel = true),
    E_EQ(Engine.EQ, Engine.EQ, lateSentinel = true),
    F_DP_HIGHER_NULL(Engine.DP, Engine.DP, sentinelEnabled = true, nullConfiguration = true),
    F_DP_TIE_NULL(Engine.DP, Engine.DP, MIN_PRIORITY, nullConfiguration = true),
    ;

    companion object {
        fun parse(
            name: String?,
        ): OwnershipCase? {
            return entries.firstOrNull { it.name == name }
        }
    }
}

internal fun canonicalRunId(
    input: String?,
): String? {
    return input?.takeIf {
        it.length == 36 && runCatching {
            UUID
                .fromString(it)
                .toString() == it
        }.getOrDefault(false)
    }
}

internal fun snapshot(
    actor: String,
    run: String,
    stage: String,
    session: Int,
    priority: Int,
    effect: AudioEffect?,
): Bundle {
    return Bundle().apply {
        putBoolean("present", effect != null)
        val prefix = "run=$run actor=$actor stage=$stage session=$session priority=$priority"
        if (effect == null) {
            Log.i(OWNERSHIP_TAG, "$prefix present=false")
            return@apply
        }
        val id = effect.id
        val descriptor = effect.descriptor
        val control = effect.hasControl()
        val enabled = effect.enabled
        val configResult = runCatching { effect.configuration() }
        val config = configResult.getOrNull()
        putInt("id", id)
        putString("implementation", descriptor.uuid.toString())
        putBoolean("control", control)
        putBoolean("enabled", enabled)
        putString("configuration", config)
        Log.i(
            OWNERSHIP_TAG,
            "$prefix present=true id=$id control=$control enabled=$enabled " +
                "type=${descriptor.type} uuid=${descriptor.uuid} name=${descriptor.name} implementor=${descriptor.implementor}",
        )
        configResult.exceptionOrNull()?.let {
            Log.e(OWNERSHIP_TAG, "$prefix config_unavailable", it)
        }
        config
            ?.chunked(2400)
            ?.forEachIndexed { index, part ->
                Log.i(OWNERSHIP_TAG, "$prefix config_part=$index data=$part")
            }
    }
}

private fun AudioEffect.configuration(): String {
    return when (this) {
        is DynamicsProcessing -> {
            config.toString().trim().replace("\n", " | ")
        }

        is BassBoost -> {
            "strengthSupported=$strengthSupported strength=$roundedStrength"
        }

        is Equalizer -> {
            "range=${bandLevelRange.contentToString()} preset=$currentPreset " +
                "presets=" + (0 until numberOfPresets.toInt()).joinToString {
                    getPresetName(it.toShort())
                } +
                " bands=" +
                (0 until numberOfBands.toInt()).joinToString { index ->
                    val band = index.toShort()
                    "${getCenterFreq(band)}:${getBandFreqRange(band).contentToString()}:${getBandLevel(band)}"
                }
        }

        else -> {
            error("Unexpected effect type")
        }
    }
}
