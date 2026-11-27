package com.developersbreach.bassnoir.sessionfixture

import android.app.Activity
import android.app.BroadcastOptions
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.UUID
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val RECEIVER_PACKAGE = "com.developersbreach.bassnoir"
private const val OPEN = AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION
private const val CLOSE = AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION

class FixtureActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var halfAmplitude = false
    private var stressSignal: StressSignal? = null
    private var stressWindow = StressRunWindow.SINGLE_WINDOW
    private var stressTrackGain = 0.05f
    private var activeStress: StressPlaybackSpec? = null
    private var visible = false
    private lateinit var status: TextView
    private lateinit var targeted: CheckBox
    private lateinit var shareIdentity: CheckBox

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (16 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
        }
        status = TextView(this).apply { text = "Playback stopped" }
        targeted = CheckBox(this).apply { text = "Target Bass Noir package"; isChecked = true }
        shareIdentity = CheckBox(this).apply {
            text = "Share sender identity (API 34+)"
            isEnabled = Build.VERSION.SDK_INT >= 34
            isChecked = isEnabled
        }
        controls.addView(status)
        controls.addView(targeted)
        controls.addView(shareIdentity)
        controls.button("Start playback") { startTone() }
        controls.button("Stop playback") { handler.removeCallbacksAndMessages(null); stopTone() }
        controls.button("Announce OPEN") { announceCurrent(OPEN) }
        controls.button("Announce CLOSE") { announceCurrent(CLOSE) }
        controls.button("Recreate session and announce") { recreateTone() }
        controls.button("Send invalid session") { send(OPEN, 0, packageName, direct = true) }
        controls.button("Send missing session") { send(OPEN, null, packageName, direct = true) }
        controls.button("Consent and announce current session") { consent() }
        controls.button("Revoke attachment consent") { revokeConsent() }
        controls.button("Use full PCM on next start") { if (track == null) chooseAmplitude(false) }
        controls.button("Use half PCM on next start") { if (track == null) chooseAmplitude(true) }
        controls.button("Use original Phase 0.6 signal on next start") { if (track == null) stressSignal = null }
        listOf(0.025f, 0.05f).forEach { gain ->
            controls.button("Next stress track gain · $gain") {
                if (track == null) { stressTrackGain = gain; status.text = "Next track gain · $gain" }
            }
        }
        StressRunWindow.entries.forEach { window ->
            controls.button("Next stress window · $window · ${window.durationMs / 1000}s") {
                if (track == null) { stressWindow = window; status.text = "Next window · $window" }
            }
        }
        StressSignal.entries.forEach { signal ->
            controls.button("Next stress signal · ${signal.name}") {
                if (track == null) { stressSignal = signal; status.text = "Next · $signal · $stressTrackGain track gain · $stressWindow" }
            }
        }
        setContentView(ScrollView(this).apply { addView(controls) })
        runScenario(intent.getStringExtra("scenario"))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runScenario(intent.getStringExtra("scenario"))
    }

    override fun onStart() {
        super.onStart()
        visible = true
    }

    override fun onStop() {
        visible = false
        revokeConsent()
        if (activeStress != null) stopTone()
        super.onStop()
    }

    private fun chooseAmplitude(half: Boolean) {
        halfAmplitude = half
        status.text = if (half) "Next playback · half PCM" else "Next playback · full PCM"
    }

    private fun consent() {
        val audio = track ?: return
        if (!visible || Build.VERSION.SDK_INT < 34 || !targeted.isChecked || !shareIdentity.isChecked ||
            audio.playState != AudioTrack.PLAYSTATE_PLAYING || FixtureConsentProvider.current != null) return
        val value = FixtureConsent(audio.audioSessionId, UUID.randomUUID().toString(),
            activeStress?.amplitude ?: if (halfAmplitude) "HALF" else "FULL", activeStress?.signal?.name ?: "PHASE_0_6")
        FixtureConsentProvider.current = value
        announceCurrent(OPEN)
        record("attachment_consent", value.session, "pcm_amplitude=${value.amplitude}")
    }

    private fun revokeConsent() {
        val value = FixtureConsentProvider.current?.takeIf { it.session == track?.audioSessionId } ?: return
        FixtureConsentProvider.current = null
        send(CLOSE, value.session, packageName, direct = true, forceIdentity = true)
        record("attachment_consent_revoked", value.session)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopTone()
        super.onDestroy()
    }

    private fun LinearLayout.button(label: String, action: () -> Unit) {
        addView(Button(this@FixtureActivity).apply {
            text = label
            setOnClickListener { action() }
        })
    }

    private fun startTone() {
        if (track != null) return
        val stress = stressSignal?.let { StressPlaybackSpec(it, halfAmplitude, stressWindow, stressTrackGain) }
        val pcm = stress?.pcm() ?: fixtureTone(if (halfAmplitude) 0.5 else 1.0)
        val audio = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(48_000).setChannelMask(if (stress == null) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO).build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        try {
            check(audio.write(pcm, 0, pcm.size) == pcm.size)
            check(audio.setLoopPoints(0, pcm.size / if (stress == null) 1 else 2, -1) == AudioTrack.SUCCESS)
            if (stress != null) check(audio.setVolume(stress.trackGain) == AudioTrack.SUCCESS)
            check(audio.audioSessionId > 0)
            audio.play()
            check(audio.playState == AudioTrack.PLAYSTATE_PLAYING)
            track = audio
            if (stress != null) {
                activeStress = stress
                record("stress_signal", audio.audioSessionId, stress.describe(pcm))
                handler.postDelayed({ if (track === audio) stopTone() }, stress.window.durationMs)
            }
            status.text = "Playing · session ${audio.audioSessionId}"
            record("playback_started", audio.audioSessionId, "pcm_amplitude=${if (halfAmplitude) "HALF" else "FULL"}")
            handler.postDelayed({
                if (track === audio) record("playback_route", audio.audioSessionId, "route_type=${audio.routedDevice?.type ?: "-"}")
            }, 400)
        } catch (error: RuntimeException) {
            audio.release()
            status.text = "Playback unavailable · ${error.javaClass.simpleName}"
            record("playback_error", null, "error=${error.javaClass.simpleName}")
        }
    }

    private fun stopTone() {
        val audio = track ?: return
        val session = audio.audioSessionId
        revokeConsent()
        track = null
        activeStress = null
        try {
            audio.stop()
        } finally {
            audio.release()
            status.text = "Playback stopped · last session $session"
            record("playback_stopped", session)
        }
    }

    private fun recreateTone() {
        if (FixtureConsentProvider.current == null) announceCurrent(CLOSE)
        stopTone()
        startTone()
        announceCurrent(OPEN)
    }

    private fun announceCurrent(action: String) {
        val session = track?.audioSessionId
        if (session == null) {
            status.text = "Start playback to obtain a native session"
            return
        }
        send(action, session, packageName, targeted.isChecked)
    }

    private fun send(action: String, session: Int?, reportedPackage: String, direct: Boolean, forceIdentity: Boolean = false) {
        val announcement = Intent(action).putExtra(AudioEffect.EXTRA_PACKAGE_NAME, reportedPackage)
            .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        if (session != null) announcement.putExtra(AudioEffect.EXTRA_AUDIO_SESSION, session)
        if (direct) announcement.setPackage(RECEIVER_PACKAGE)
        val share = Build.VERSION.SDK_INT >= 34 && (forceIdentity || shareIdentity.isChecked)
        if (Build.VERSION.SDK_INT >= 34 && share) {
            sendBroadcast(announcement, null, BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle())
        } else {
            sendBroadcast(announcement)
        }
        val target = if (direct) "package_targeted" else "implicit"
        record("announcement_sent", track?.audioSessionId,
            "action=$action sent_session=${session ?: "-"} target=$target share_identity=$share reported_package=$reportedPackage")
    }

    // Bounded device test cases allow the observer to stay visible without a background service.
    private fun runScenario(scenario: String?) {
        if (scenario == "QUIET_CAPTURE") {
            handler.removeCallbacksAndMessages(null)
            stopTone()
            if (Build.VERSION.SDK_INT < 33) return
            val manager = getSystemService(AudioManager::class.java)
            val expected = intent.getIntExtra("authorized_level", -1)
            val route = manager.getAudioDevicesForAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            if (expected !in listOf(8,10) || manager.getStreamVolume(AudioManager.STREAM_MUSIC) != expected ||
                route.size != 1 || route.single().type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                record("playback_aborted", null, "reason=unverified_authorized_level_or_route")
                return
            }
            halfAmplitude = intent.getBooleanExtra("half", false)
            val quiet = intent.getStringExtra("quiet_signal")
            stressSignal = if (quiet != null) {
                StressSignal.entries.firstOrNull { it.name == quiet && it in QUIET_PLACEMENT_SIGNALS } ?: return
            } else if (intent.getBooleanExtra("stereo",false)) StressSignal.QUIET_UNEQUAL_STEREO else StressSignal.QUIET_BASS_MID
            stressTrackGain = intent.getFloatExtra("track_gain",0.025f)
            if (stressTrackGain !in listOf(0.025f,0.05f)) return
            stressWindow = StressRunWindow.DEPTH_SEQUENCE
            targeted.isChecked = true
            shareIdentity.isChecked = Build.VERSION.SDK_INT >= 34
            handler.postDelayed({ startTone(); consent() }, 500)
            return
        }
        if (scenario !in setOf("A", "A_BEFORE", "B", "B_PRIVATE", "C", "D", "E")) return
        handler.removeCallbacksAndMessages(null)
        stopTone()
        halfAmplitude = false
        stressSignal = null
        targeted.isChecked = scenario != "C"
        shareIdentity.isChecked = Build.VERSION.SDK_INT >= 34 && scenario != "B_PRIVATE"
        record("scenario_selected", null, "scenario=$scenario")
        val start = if (scenario == "A_BEFORE") 0L else 6_000L
        handler.postDelayed({ startTone() }, start)
        if (scenario in setOf("B", "B_PRIVATE", "C", "D")) {
            handler.postDelayed({ announceCurrent(OPEN) }, start + 1_000)
            if (scenario == "D") handler.postDelayed({ recreateTone() }, start + 4_000)
            handler.postDelayed({ announceCurrent(CLOSE) }, start + 8_000)
        }
        if (scenario == "E") {
            handler.postDelayed({
                announceCurrent(CLOSE)
                send(OPEN, null, packageName, direct = true)
                send(OPEN, 0, packageName, direct = true)
                announceCurrent(OPEN)
                announceCurrent(OPEN)
                send(OPEN, track?.audioSessionId, "example.unverified", direct = true)
                announceCurrent(CLOSE)
                announceCurrent(CLOSE)
            }, start + 1_000)
        }
        handler.postDelayed({ stopTone() }, start + 10_000)
    }

    private fun record(action: String, session: Int?, details: String = "") {
        Log.d(
            "BassNoirDiag",
            "event=EXTERNAL_FIXTURE ts_ms=${System.currentTimeMillis()} fixture_action=$action " +
                "fixture_session=${session ?: "-"} $details"
        )
    }
}

// Full-amplitude Phase 0.6 fixture specification. The original generator is unchanged.
private fun fixtureTone(scale: Double): ShortArray = ShortArray(1024 * 48) { index ->
    val phase = 2 * PI * (index % 1024) / 1024
    val sample = 0.08 * sin(phase) + 0.09 * sin(2 * phase) +
        0.06 * sin(4 * phase) + 0.03 * sin(20 * phase)
    (sample * Short.MAX_VALUE * scale).roundToInt().toShort()
}
