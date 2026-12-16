package com.developersbreach.bassnoir.sessionfixture

import android.app.Activity
import android.app.ActivityOptions
import android.app.BroadcastOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.widget.TextView
import java.util.UUID

private const val TAG = "BassNoirProvenance"
private const val LAB = "com.developersbreach.bassnoir"
private const val PREFIX = "$LAB.provenance"
private const val PANEL = "$LAB.feasibility.provenance.EffectPanelProbeActivity"
private const val LAB_RECEIVER = "$LAB.feasibility.provenance.PanelProbeReceiver"
private const val OPEN = AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION
private const val CLOSE = AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION

/** Separate from playback and fixture consent. Allocates IDs without creating audio tracks. */
class FixtureProvenanceActivity : Activity() {

    private enum class Case {
        DIRECT,
        DIRECT_SHARED,
        PACKAGE,
        RESOLVED,
        CHOOSER,
        MANUAL,
        PANEL_MISMATCH,
        TARGETED_COLD,
        TARGETED_VISIBLE,
        IMPLICIT_VISIBLE,
        EXPLICIT_COLD,
        MISMATCHED_SESSION,
    }

    private data class Message(
        val action: String,
        val id: Any?,
        val claimedPackage: String,
        val share: Boolean = true,
        val stale: Boolean = false,
    )

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var trace: String

    override fun onCreate(
        savedInstanceState: Bundle?,
    ) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "Effect controller fixture · no playback" })
        trace = savedInstanceState?.getString("trace") ?: UUID.randomUUID().toString()
        if (savedInstanceState == null) runCase()
    }

    @Suppress("DEPRECATION")
    private fun runCase() {
        val selected = Case.entries.firstOrNull {
            it.name == intent.getStringExtra("case")
        } ?: return
        val manager = checkNotNull(getSystemService(AudioManager::class.java))
        val session = manager.generateAudioSessionId()
        if (session <= 0) {
            record(event = "unsupported", fields = "reason=session_id_unavailable")
            return
        }
        record(event = "start", fields = "case=$selected session=$session sender_uid=${Process.myUid()}")
        val standard = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
        val candidates = packageManager.queryIntentActivities(standard, PackageManager.MATCH_DEFAULT_ONLY)
        val resolved = standard.resolveActivity(packageManager)
        record(
            event = "resolution",
            fields = "selected=${resolved?.flattenToShortString() ?: "-"} " +
                "candidates=${candidates.joinToString(
                    ",",
                ) { "${it.activityInfo.packageName}/${it.activityInfo.name}" }}",
        )
        when (selected) {
            Case.TARGETED_COLD, Case.EXPLICIT_COLD -> {
                sendTargeted(session = session, explicit = selected == Case.EXPLICIT_COLD)
            }

            Case.MISMATCHED_SESSION -> {
                val other = manager.generateAudioSessionId()
                if (other <= 0 || other == session) {
                    record(event = "unsupported", fields = "reason=second_session_id_unavailable")
                    return
                }
                record(event = "different_id", fields = "session=$session other_session=$other")
                send(
                    messages = listOf(
                        Message(OPEN, session, packageName),
                        Message(CLOSE, other, packageName),
                        Message(CLOSE, session, packageName),
                    ),
                    implicit = false,
                    explicit = false,
                )
            }

            Case.TARGETED_VISIBLE, Case.IMPLICIT_VISIBLE -> {
                val implicit = selected == Case.IMPLICIT_VISIBLE
                if (implicit && !canSendImplicit()) return
                if (launch(
                        standard = standard,
                        session = session,
                        selected = Case.DIRECT_SHARED,
                        resolved = resolved,
                    )
                ) {
                    handler.postDelayed(
                        {
                            if (implicit && canSendImplicit()) {
                                sendImplicit(session = session)
                            }
                            if (!implicit) {
                                sendTargeted(session = session)
                            }
                        },
                        1_600,
                    )
                }
            }

            else -> {
                launch(standard = standard, session = session, selected = selected, resolved = resolved)
            }
        }
    }

    private fun launch(
        standard: Intent,
        session: Int,
        selected: Case,
        resolved: ComponentName?,
    ): Boolean {
        val shared = selected == Case.DIRECT_SHARED || selected == Case.PANEL_MISMATCH
        val forResult = selected != Case.MANUAL
        if (selected == Case.RESOLVED && resolved != ComponentName(LAB, PANEL)) {
            record(event = "blocked", fields = "reason=resolver_not_observation_panel")
            return false
        }
        val request = standard
            .putExtra(
                AudioEffect.EXTRA_AUDIO_SESSION,
                session,
            ).putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            .putExtra(
                AudioEffect.EXTRA_PACKAGE_NAME,
                if (selected == Case.PANEL_MISMATCH) LAB else packageName,
            ).putExtra("$PREFIX.TRACE", trace)
        when (selected) {
            Case.PACKAGE, Case.CHOOSER -> request.setPackage(LAB)
            Case.RESOLVED -> Unit
            else -> request.setClassName(LAB, PANEL)
        }
        val launchIntent = if (selected == Case.CHOOSER) {
            Intent.createChooser(request, "Choose observation panel")
        } else {
            request
        }
        val options = ActivityOptions
            .makeBasic()
            .apply {
                if (Build.VERSION.SDK_INT >= 34) {
                    setShareIdentityEnabled(shared)
                }
            }.toBundle()
        record(event = "launch", fields = "case=$selected share=$shared for_result=$forResult session=$session")
        return try {
            if (forResult) {
                startActivityForResult(launchIntent, 1, options)
            } else {
                startActivity(launchIntent, options)
            }
            true
        } catch (_: ActivityNotFoundException) {
            record(event = "blocked", fields = "reason=observation_panel_unavailable")
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun canSendImplicit(): Boolean {
        // Use only an isolated test image. Avoid asking any actual controller to open a session.
        val other = listOf(OPEN, CLOSE)
            .flatMap { action ->
                packageManager.queryBroadcastReceivers(Intent(action), 0)
            }.map { it.activityInfo.name }
            .distinct()
            .filter { it != LAB_RECEIVER }
        val allowed = intent.getBooleanExtra("isolated_test_image", false) && other.isEmpty()
        record(
            event = "implicit_check",
            fields = "allowed=$allowed other_receivers=${other.joinToString(",").ifEmpty { "-" }}",
        )
        return allowed
    }

    private fun sendTargeted(
        session: Int,
        explicit: Boolean = false,
    ) {
        val messages = if (explicit) {
            listOf(Message(OPEN, session, packageName), Message(CLOSE, session, packageName))
        } else {
            listOf(
                Message(OPEN, session, packageName),
                Message(OPEN, session, packageName),
                Message(OPEN, session, LAB),
                Message(CLOSE, session, packageName),
                Message(OPEN, session, packageName, share = false, stale = true),
                Message(CLOSE, session, packageName, share = false),
                Message(OPEN, null, packageName),
                Message(OPEN, "wrong_type", packageName),
                Message(OPEN, 0, packageName),
            )
        }
        send(messages = messages, implicit = false, explicit = explicit)
    }

    private fun sendImplicit(
        session: Int,
    ) {
        send(
            messages = listOf(
                Message(OPEN, session, packageName),
                Message(CLOSE, session, packageName),
                Message(OPEN, session, packageName, share = false),
                Message(CLOSE, session, packageName, share = false),
            ),
            implicit = true,
            explicit = false,
        )
    }

    private fun send(
        messages: List<Message>,
        implicit: Boolean,
        explicit: Boolean,
    ) {
        messages.forEachIndexed { index, message ->
            handler.postDelayed(
                {
                    val outgoing = Intent(message.action).apply {
                        if (!implicit) {
                            setPackage(LAB)
                        }
                        if (explicit) {
                            setClassName(LAB, LAB_RECEIVER)
                        }
                        when (val id = message.id) {
                            is Int -> putExtra(AudioEffect.EXTRA_AUDIO_SESSION, id)
                            is String -> putExtra(AudioEffect.EXTRA_AUDIO_SESSION, id)
                        }
                        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, message.claimedPackage)
                        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                        putExtra("$PREFIX.TRACE", trace)
                        putExtra("$PREFIX.SEQUENCE", index + 1)
                        val now = SystemClock.elapsedRealtime()
                        putExtra(
                            "$PREFIX.SENT_AT",
                            if (message.stale) {
                                (now - 60_000).coerceAtLeast(0)
                            } else {
                                now
                            },
                        )
                    }
                    record(
                        event = "send",
                        fields = "seq=${index + 1} action=${message.action.substringAfterLast('.')} " +
                            "implicit=$implicit explicit=$explicit share=${message.share} stale=${message.stale}",
                    )
                    if (Build.VERSION.SDK_INT >= 34) {
                        val options = BroadcastOptions
                            .makeBasic()
                            .apply {
                                setShareIdentityEnabled(message.share)
                            }.toBundle()
                        sendBroadcast(outgoing, null, options)
                    } else {
                        sendBroadcast(outgoing)
                    }
                },
                index * 240L,
            )
        }
    }

    @Deprecated("Uses the standard result-based effect panel contract")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        record(
            event = "result",
            fields = "request=$requestCode result=$resultCode " +
                "trace_matches=${data?.getStringExtra("$PREFIX.TRACE") == trace} has_data=${data != null}",
        )
    }

    override fun onSaveInstanceState(
        outState: Bundle,
    ) {
        outState.putString("trace", trace)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun record(
        event: String,
        fields: String,
    ): Int {
        return Log.i(TAG, "fixture=$event trace=$trace $fields")
    }
}
