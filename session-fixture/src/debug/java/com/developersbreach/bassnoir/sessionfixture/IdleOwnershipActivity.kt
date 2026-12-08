package com.developersbreach.bassnoir.sessionfixture

import android.app.Activity
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.widget.TextView
import com.developersbreach.bassnoir.ownership.Engine
import com.developersbreach.bassnoir.ownership.OWNERSHIP_TAG
import com.developersbreach.bassnoir.ownership.OwnershipCase
import com.developersbreach.bassnoir.ownership.canonicalRunId
import com.developersbreach.bassnoir.ownership.snapshot
import java.util.UUID

class IdleOwnershipActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var run: IdleOwnershipRun? = null

    override fun onCreate(
        savedInstanceState: Bundle?,
    ) {
        super.onCreate(savedInstanceState)
        val runId = canonicalRunId(input = intent.getStringExtra("authorize_idle_ownership"))
        val case = OwnershipCase.parse(intent.getStringExtra("ownership_case"))
        if (savedInstanceState != null || runId == null || case == null) {
            finish()
            return
        }

        setContentView(TextView(this).apply { text = "Idle ownership fixture\n${case.name}" })
        run = runCatching {
            IdleOwnershipRuns.arm(runId, case)
        }.onFailure {
            Log.e(OWNERSHIP_TAG, "run=$runId actor=fixture arm_failed case=${case.name}", it)
        }.getOrNull()
        if (run == null) {
            finish()
            return
        }
        handler.postDelayed({ finish() }, IdleOwnershipRuns.LEASE_MS)
    }

    override fun onStop() {
        handler.removeCallbacksAndMessages(null)
        run?.let(IdleOwnershipRuns::revoke)
        run = null
        super.onStop()
    }
}

internal object IdleOwnershipRuns {

    const val LEASE_MS = 40_000L
    private var current: IdleOwnershipRun? = null

    @Synchronized
    fun arm(
        runId: String,
        case: OwnershipCase,
    ): IdleOwnershipRun {
        check(current == null)
        val track = AudioTrack
            .Builder()
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            ).setAudioFormat(
                AudioFormat
                    .Builder()
                    .setSampleRate(
                        48_000,
                    ).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            ).setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        val run = IdleOwnershipRun(id = runId, case = case, track = track)
        try {
            check(run.isIdle())
            if (case.sentinel != null && !case.lateSentinel) run.constructSentinel()
            run.read("armed")
            current = run
            Log.i(
                OWNERSHIP_TAG,
                "run=$runId actor=fixture armed case=${case.name} " +
                    "session=${track.audioSessionId} uid=${Process.myUid()} pid=${Process.myPid()} idle=true",
            )
            return run
        } catch (failure: RuntimeException) {
            run.close()
            throw failure
        }
    }

    @Synchronized
    fun call(
        method: String,
        runId: String?,
        extras: Bundle?,
        callerUid: Int,
    ): Bundle? {
        val run = current?.takeIf {
            it.id == runId && it.isIdle() && SystemClock.elapsedRealtime() < it.deadline
        } ?: return null
        if (method == "claim") {
            return run.claim(extras, callerUid)
        }
        if (!run.authorizes(extras, callerUid)) {
            return null
        }
        return when (method) {
            "before" -> {
                run.read("before")
            }

            "after_constructor" -> {
                run.read("after_constructor")
            }

            "after_arrival" -> {
                run.read("after_arrival")
            }

            "after_release" -> {
                run.read("after_release")
            }

            "arrive" -> {
                if (!run.case.lateSentinel || run.sentinelAttempted) return null
                run.constructSentinel()
                run.read("arrival")
            }

            "finish" -> {
                revoke(run = run)
                Bundle.EMPTY
            }

            else -> {
                null
            }
        }
    }

    @Synchronized
    fun revoke(
        run: IdleOwnershipRun,
    ) {
        if (current !== run) return
        current = null
        run.close()
    }
}

internal class IdleOwnershipRun(
    val id: String,
    val case: OwnershipCase,
    private val track: AudioTrack,
) {

    val deadline = SystemClock.elapsedRealtime() + IdleOwnershipRuns.LEASE_MS
    private val session = track.audioSessionId
    private var sentinel: AudioEffect? = null
    var sentinelAttempted = false
        private set
    private var ownerUid: Int? = null
    private val lease = UUID.randomUUID().toString()

    fun isIdle(): Boolean {
        return session > 0 && track.state == AudioTrack.STATE_INITIALIZED &&
            track.playState == AudioTrack.PLAYSTATE_STOPPED && track.playbackHeadPosition == 0
    }

    fun claim(
        extras: Bundle?,
        uid: Int,
    ): Bundle? {
        val nonce = canonicalRunId(input = extras?.getString("nonce")) ?: return null
        if (ownerUid != null || extras?.getString("case") != case.name) {
            return null
        }
        ownerUid = uid
        return Bundle().apply {
            putString("nonce", nonce)
            putString("lease", lease)
            putString("case", case.name)
            putInt("session", session)
            putInt("fixture_uid", Process.myUid())
            putLong("deadline", deadline)
        }
    }

    fun authorizes(
        extras: Bundle?,
        uid: Int,
    ): Boolean {
        return uid == ownerUid && extras?.getString("lease") == lease
    }

    fun constructSentinel() {
        val kind = checkNotNull(case.sentinel)
        check(isIdle() && !sentinelAttempted)
        sentinelAttempted = true
        val dynamics = if (kind == Engine.DP) {
            DynamicsProcessing.Config
                .Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    1,
                    true,
                    2,
                    false,
                    0,
                    false,
                    0,
                    false,
                ).setPreEqAllChannelsTo(
                    DynamicsProcessing
                        .Eq(true, true, 2)
                        .apply {
                            setBand(0, DynamicsProcessing.EqBand(true, 71f, -4.25f))
                            setBand(1, DynamicsProcessing.EqBand(true, 1177f, 2.5f))
                        },
                ).setInputGainAllChannelsTo(-7f)
                .build()
        } else {
            null
        }
        Log.i(
            OWNERSHIP_TAG,
            "run=$id actor=fixture constructor=begin engine=$kind " +
                "session=$session priority=${case.sentinelPriority}",
        )
        val effect = kind.construct(case.sentinelPriority, session, dynamics)
        sentinel = effect
        Log.i(OWNERSHIP_TAG, "run=$id actor=fixture constructor=returned engine=$kind session=$session")
        effect.setControlStatusListener { _, control ->
            Log.i(OWNERSHIP_TAG, "run=$id actor=fixture event=control control=$control session=$session")
        }
        effect.setEnableStatusListener { _, enabled ->
            Log.i(OWNERSHIP_TAG, "run=$id actor=fixture event=enable enabled=$enabled session=$session")
        }
        check(effect.hasControl()) { "Fixture did not acquire sentinel control." }
        when (effect) {
            is BassBoost -> if (effect.strengthSupported) {
                effect.setStrength(683)
            }

            is Equalizer -> for (band in 0 until effect.numberOfBands.toInt()) {
                val range = effect.bandLevelRange
                val gain = if (band % 2 == 0) 430 else -290
                effect.setBandLevel(
                    band.toShort(),
                    gain
                        .coerceIn(range[0].toInt(), range[1].toInt())
                        .toShort(),
                )
            }
        }
        check(effect.setEnabled(case.sentinelEnabled) == AudioEffect.SUCCESS)
        check(effect.enabled == case.sentinelEnabled)
    }

    fun read(
        stage: String,
    ): Bundle {
        check(isIdle())
        return snapshot(
            actor = "fixture",
            run = id,
            stage = stage,
            session = session,
            priority = case.sentinelPriority,
            effect = sentinel,
        )
    }

    fun close() {
        val idleBeforeRelease = isIdle()
        try {
            sentinel?.release()
        } finally {
            track.release()
            Log.i(OWNERSHIP_TAG, "run=$id actor=fixture stage=closed session=$session idle=$idleBeforeRelease")
        }
    }
}
