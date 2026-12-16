package com.developersbreach.bassnoir.ownership

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.developersbreach.bassnoir.audio.engine.ReferenceDynamicsProfile
import com.developersbreach.bassnoir.audio.engine.initialConfig
import java.util.UUID
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IdleOwnershipTest {

    @Test
    fun runAuthorizedCase() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("idleOwnership") == "authorize")
        val run = requireNotNull(canonicalRunId(input = args.getString("ownershipRun")))
        val case = requireNotNull(OwnershipCase.parse(args.getString("ownershipCase")))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        val fixture: IdleFixtureClient = IdleFixtureClient(context = context, run = run, case = case)
        val lease = fixture.claim()
        val session = lease.getInt("session")
        val controller = ControllerAttempt(run = run, session = session)
        try {
            val before = fixture.read(stage = "before")
            val preexisting = case.sentinel != null && !case.lateSentinel
            check(before.getBoolean("present") == preexisting)
            if (preexisting) {
                check(before.getBoolean("control") && before.getString("configuration") != null)
                check(before.getBoolean("enabled") == case.sentinelEnabled)
            }
            Log.i(
                OWNERSHIP_TAG,
                "run=$run actor=controller stage=authorized case=${case.name} session=$session " +
                    "uid=${Process.myUid()} pid=${Process.myPid()} priority=$MIN_PRIORITY",
            )
            observe()
            check(SystemClock.elapsedRealtime() + 7_000 < lease.getLong("deadline"))
            controller.construct(case)
            fixture.read(stage = "after_constructor")
            observe()
            if (case.lateSentinel && controller.hasControl()) {
                controller.armControlLoss()
                fixture.read(stage = "arrive")
                controller.checkForLostControl()
                fixture.read(stage = "after_arrival")
                observe()
                controller.checkForLostControl()
            }
            controller.release("explicit_end")
            fixture.read(stage = "after_release")
            observe()
        } finally {
            try {
                controller.release("finally")
            } finally {
                if (fixture.finish()) {
                    Log.i(
                        OWNERSHIP_TAG,
                        "run=$run actor=controller stage=after_fixture_closed " +
                            "session=$session pid=${Process.myPid()}",
                    )
                    // The host can examine cleanup while this instrumentation process still lives.
                    observe()
                }
            }
        }
    }

    private fun observe() {
        SystemClock.sleep(1200)
    }
}

private class IdleFixtureClient(
    private val context: Context,
    private val run: String,
    private val case: OwnershipCase,
) {

    private val endpoint = Uri.parse("content://$OWNERSHIP_AUTHORITY")
    private var lease: String? = null

    fun claim(): Bundle {
        val packages = context.packageManager
        val provider = checkNotNull(packages.resolveContentProvider(OWNERSHIP_AUTHORITY, 0))
        val fixture = provider.applicationInfo
        check(provider.packageName == FIXTURE_PACKAGE && fixture.uid != Process.myUid())
        check(fixture.flags and ApplicationInfo.FLAG_TEST_ONLY != 0)
        check(packages.checkSignatures(Process.myUid(), fixture.uid) == PackageManager.SIGNATURE_MATCH)

        val nonce = UUID.randomUUID().toString()
        val request = Bundle().apply {
            putString("case", case.name)
            putString("nonce", nonce)
        }
        val claim = checkNotNull(context.contentResolver.call(endpoint, "claim", run, request))
        check(claim.getString("nonce") == nonce && claim.getString("case") == case.name)
        check(claim.getInt("session") > 0 && claim.getInt("fixture_uid") == fixture.uid)
        check(SystemClock.elapsedRealtime() < claim.getLong("deadline"))
        lease = requireNotNull(canonicalRunId(input = claim.getString("lease")))
        check(context.contentResolver.call(endpoint, "claim", run, request) == null) {
            "An idle fixture generation must not issue a second lease."
        }
        check(context.contentResolver.call(endpoint, "before", run, Bundle.EMPTY) == null) {
            "An idle fixture generation must reject an unauthenticated follow-up."
        }
        return claim
    }

    fun read(
        stage: String,
    ): Bundle {
        return checkNotNull(
            context.contentResolver.call(
                endpoint,
                stage,
                run,
                Bundle().apply {
                    putString("lease", checkNotNull(lease))
                },
            ),
        ) { "Idle fixture revoked the lease before $stage." }
    }

    fun finish(): Boolean {
        return runCatching {
            read(stage = "finish")
        }.onFailure {
            Log.e(OWNERSHIP_TAG, "run=$run actor=controller cleanup=fixture_revoked_or_failed", it)
        }.isSuccess
    }
}

private class ControllerAttempt(
    private val run: String,
    private val session: Int,
) {

    private var handle: AudioEffect? = null
    private var releaseOnLoss = false

    @Synchronized
    fun construct(
        case: OwnershipCase,
    ) {
        val type = case.controller
        val config = if (type == Engine.DP && !case.nullConfiguration) {
            ReferenceDynamicsProfile().initialConfig()
        } else {
            null
        }
        Log.i(
            OWNERSHIP_TAG,
            "run=$run actor=controller constructor=begin engine=$type session=$session " +
                "priority=$MIN_PRIORITY null_configuration=${case.nullConfiguration}",
        )
        val effect = try {
            type.construct(MIN_PRIORITY, session, config)
        } catch (failure: RuntimeException) {
            Log.e(OWNERSHIP_TAG, "run=$run actor=controller constructor=threw engine=$type session=$session", failure)
            return
        }
        handle = effect
        Log.i(OWNERSHIP_TAG, "run=$run actor=controller constructor=returned engine=$type session=$session")
        effect.setControlStatusListener { _, control ->
            onControlEvent(control = control)
        }
        effect.setEnableStatusListener { _, enabled ->
            Log.i(OWNERSHIP_TAG, "run=$run actor=controller event=enable enabled=$enabled session=$session")
        }
        snapshot(
            actor = "controller",
            run = run,
            stage = "after_constructor",
            session = session,
            priority = MIN_PRIORITY,
            effect = effect,
        )
    }

    @Synchronized
    fun hasControl(): Boolean {
        return handle?.hasControl() == true
    }

    @Synchronized
    fun armControlLoss() {
        check(hasControl())
        releaseOnLoss = true
    }

    @Synchronized
    fun checkForLostControl() {
        if (releaseOnLoss && handle?.hasControl() == false) {
            release(reason = "control_read_lost")
        }
    }

    @Synchronized
    private fun onControlEvent(
        control: Boolean,
    ) {
        Log.i(OWNERSHIP_TAG, "run=$run actor=controller event=control control=$control session=$session")
        if (releaseOnLoss && !control) {
            release(reason = "control_callback_lost")
        }
    }

    @Synchronized
    fun release(
        reason: String,
    ) {
        val effect = handle ?: return
        handle = null
        try {
            snapshot(
                actor = "controller",
                run = run,
                stage = "before_release",
                session = session,
                priority = MIN_PRIORITY,
                effect = effect,
            )
        } finally {
            effect.release()
            Log.i(OWNERSHIP_TAG, "run=$run actor=controller released=true session=$session reason=$reason")
        }
    }
}
