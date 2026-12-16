package com.developersbreach.bassnoir.audio.engine

import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.DynamicsProcessing
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.developersbreach.bassnoir.feasibility.session.HeadroomProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DynamicsFrameworkConfigTest {

    private val profile = ReferenceDynamicsProfile()

    @Test
    fun experimentalNativeTransitionsReadBackBothChannelsAndRelease() {
        // No playback: native configuration verification, not limiter-performance evidence.
        val track = AudioTrack
            .Builder()
            .setAudioFormat(
                AudioFormat
                    .Builder()
                    .setSampleRate(48000)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            ).setBufferSizeInBytes(8192)
            .build()
        try {
            for (candidate in HeadroomProfile.entries) {
                val native = DynamicsProcessing(Int.MIN_VALUE, track.audioSessionId, profile.initialConfig())
                val probe = ReferenceDynamicsEffect(
                    effect = native,
                    sessionId = track.audioSessionId,
                    profile = profile,
                    reportEvent = { _, _, _ -> },
                    onChanged = {},
                    experimentalInputGain = candidate
                        .takeUnless {
                            it == HeadroomProfile.REFERENCE
                        }?.let { it::inputGainDb },
                )
                try {
                    probe.enable(0)
                    for (depth in listOf(0, 50, 100, 50, 0)) {
                        probe.setDepth(depth)
                        val reading = probe.read()
                        assertTrue(reading.enabled && reading.controllable)
                        assertEquals(2, native.channelCount)
                        repeat(2) { channel ->
                            assertEquals(
                                candidate.inputGainDb(depth),
                                native.getInputGainByChannelIndex(channel),
                                0.05f,
                            )
                            assertEquals(
                                depth > 0,
                                native
                                    .getPreEqByChannelIndex(channel)
                                    .isEnabled,
                            )
                            assertEquals(
                                depth > 0,
                                native
                                    .getLimiterByChannelIndex(channel)
                                    .isEnabled,
                            )
                        }
                    }
                } finally {
                    probe.close()
                }
            }
        } finally {
            track.release()
        }
    }

    @Test
    fun initialChannelTemplateIsNeutral() {
        val config = profile.initialConfig()
        val channel = config.getChannelByChannelIndex(0)
        assertEquals(0f, channel.inputGain, 0f)
        assertTrue(channel.preEq.isInUse)
        assertFalse(channel.preEq.isEnabled)
        assertFalse(channel.mbc.isInUse)
        assertFalse(channel.postEq.isInUse)
        assertTrue(channel.limiter.isInUse)
        assertFalse(channel.limiter.isEnabled)
    }

    @Test
    fun frameworkStagesKeepTheRequestedBandsAndLimiterAtEachDepth() {
        val cutoffs = listOf(20f, 65f, 130f, 250f, 500f, 2500f, 12000f)
        val full = listOf(0f, 6f, 4.5f, 1.8f, 0f, 0f, 0f)
        for (depth in listOf(0, 50, 100)) {
            val eq = profile.preEq(depth)
            val limiter = profile.limiter.stage(enabled = depth > 0)
            assertEquals(depth > 0, eq.isEnabled)
            assertEquals(depth > 0, limiter.isEnabled)
            assertEquals(cutoffs.size, eq.bandCount)
            cutoffs.forEachIndexed { index, frequency ->
                val band = eq.getBand(index)
                assertEquals(frequency, band.cutoffFrequency, 0f)
                assertEquals(full[index] * depth / 100, band.gain, 1e-6f)
                assertTrue(band.isEnabled)
            }
            assertEquals(-1f, limiter.threshold, 0f)
            assertEquals(10f, limiter.ratio, 0f)
            assertEquals(1f, limiter.attackTime, 0f)
            assertEquals(80f, limiter.releaseTime, 0f)
            assertEquals(0f, limiter.postGain, 0f)
            assertEquals(0, limiter.linkGroup)
        }
    }
}
