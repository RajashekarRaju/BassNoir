package com.developersbreach.bassnoir.feasibility.probe

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.util.Log
import com.developersbreach.bassnoir.audio.AUDIO_PROBE_TAG
import com.developersbreach.bassnoir.audio.engine.BassBoostProbe
import com.developersbreach.bassnoir.audio.engine.EqualizerProbe
import com.developersbreach.bassnoir.audio.engine.ProbeEffect
import com.developersbreach.bassnoir.audio.engine.ProbeEngine
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsEffect
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsProfile
import com.developersbreach.bassnoir.audio.engine.initialConfig
import com.developersbreach.bassnoir.audio.session.diagRoute
import com.developersbreach.bassnoir.feasibility.diagnostics.ProbeDiagnostics

internal class AndroidAudioProbe(
    private val dynamicsProfile: ReferenceDynamicsProfile = ReferenceDynamicsProfile(),
    private val diagnostics: ProbeDiagnostics = ProbeDiagnostics(),
) : AudioProbeBackend {

    override fun playTone(
        amplitude: ToneAmplitude,
    ): ProbeTone {
        val samples = makeProbeTestTone(amplitude = amplitude)
        val track = AudioTrack
            .Builder()
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            ).setAudioFormat(
                AudioFormat
                    .Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TEST_TONE_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            ).setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        try {
            val written = track.write(samples, 0, samples.size)
            check(written == samples.size) { "AudioTrack wrote $written of ${samples.size} samples." }
            val loopResult = track.setLoopPoints(0, samples.size, -1)
            check(loopResult == AudioTrack.SUCCESS) { "AudioTrack rejected the loop ($loopResult)." }
            val sessionId = track.audioSessionId
            check(sessionId > 0) { "AudioTrack returned no valid session ID." }
            track.play()
            check(track.playState == AudioTrack.PLAYSTATE_PLAYING) { "AudioTrack did not start." }
            if (diagnostics.enabled) diagnostics.ownedRoute = { track.routedDevice?.let { "track:${it.diagRoute()}" } }
            return AudioTrackTone(track = track, sessionId = sessionId, diagnostics = diagnostics)
        } catch (error: RuntimeException) {
            try {
                track.release()
            } catch (cleanup: RuntimeException) {
                error.addSuppressed(cleanup)
            }
            throw error
        }
    }

    override fun attach(
        engine: ProbeEngine,
        sessionId: Int,
        onChanged: (Boolean) -> Unit,
    ): ProbeEffect {
        // Use neutral priority so the probe does not deliberately take control from another client.
        Log.i(AUDIO_PROBE_TAG, "Attaching ${engine.label} to session=$sessionId")
        diagnostics.event("EFFECT_INIT", sessionId) { "action=attach_attempt priority=0 route=${diagnostics.route()}" }
        return try {
            when (engine) {
                ProbeEngine.BASS_BOOST -> {
                    openProbe(effect = BassBoost(0, sessionId), sessionId = sessionId) {
                        BassBoostProbe(effect = it, onChanged = onChanged)
                    }
                }

                ProbeEngine.EQUALIZER -> {
                    openProbe(effect = Equalizer(0, sessionId), sessionId = sessionId) {
                        EqualizerProbe(effect = it, sessionId = sessionId, onChanged = onChanged)
                    }
                }

                ProbeEngine.DYNAMICS_PROCESSING -> {
                    if (sessionId == 0) {
                        Log.w(AUDIO_PROBE_TAG, "DynamicsProcessing global session 0 is experimental")
                    }
                    // DynamicsProcessing configures the native engine inside its constructor.
                    // A public handle cannot snapshot the shared configuration before that point.
                    openProbe(
                        effect = DynamicsProcessing(0, sessionId, dynamicsProfile.initialConfig()),
                        sessionId = sessionId,
                    ) {
                        ReferenceDynamicsEffect(
                            effect = it,
                            sessionId = sessionId,
                            profile = dynamicsProfile,
                            reportEvent = diagnostics.takeIf { it.enabled }?.let { it::event },
                            onChanged = onChanged,
                        )
                    }
                }
            }
        } catch (error: RuntimeException) {
            Log.w(AUDIO_PROBE_TAG, "${engine.label} attach failed on session=$sessionId", error)
            diagnostics.event("ERROR", sessionId) {
                "operation=effect_attach exception=${error.javaClass.simpleName} detail=\"${error.message}\""
            }
            throw error
        }
    }

    private fun <T : AudioEffect> openProbe(
        effect: T,
        sessionId: Int,
        wrap: (T) -> ProbeEffect,
    ): ProbeEffect {
        try {
            diagnostics.event("EFFECT_INIT", sessionId) {
                runCatching {
                    val descriptor = effect.descriptor
                    "action=attached native_effect_id=${effect.id} descriptor=\"${descriptor.name}\" " +
                        "implementation_uuid=${descriptor.uuid} type_uuid=${descriptor.type} " +
                        "implementor=\"${descriptor.implementor}\" " +
                        "connect_mode=${descriptor.connectMode} enabled=${effect.enabled} control=${effect.hasControl()}"
                }.getOrDefault("action=attached descriptor=unavailable")
            }
            return wrap(effect)
        } catch (error: RuntimeException) {
            try {
                effect.release()
            } catch (cleanup: RuntimeException) {
                error.addSuppressed(cleanup)
            }
            throw error
        }
    }
}

private class AudioTrackTone(
    private val track: AudioTrack,
    override val sessionId: Int,
    private val diagnostics: ProbeDiagnostics,
) : ProbeTone {

    override fun close() {
        diagnostics.ownedRoute = null
        try {
            track.stop()
        } finally {
            track.release()
            diagnostics.event("RESOURCE_RELEASE", sessionId) { "resource=test_tone" }
        }
    }
}
