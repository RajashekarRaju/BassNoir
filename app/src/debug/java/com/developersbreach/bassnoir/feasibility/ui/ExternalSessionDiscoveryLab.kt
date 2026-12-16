package com.developersbreach.bassnoir.feasibility.ui

import android.content.Intent
import android.media.AudioManager
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.developersbreach.bassnoir.feasibility.capture.FixtureCaptureService
import com.developersbreach.bassnoir.feasibility.diagnostics.logExternalSessionEvent
import com.developersbreach.bassnoir.feasibility.probe.AudioProbeController
import com.developersbreach.bassnoir.feasibility.session.AndroidExternalSessionPlatform
import com.developersbreach.bassnoir.feasibility.session.ExternalSessionObserver
import com.developersbreach.bassnoir.feasibility.session.ObservationRegistration
import com.developersbreach.bassnoir.feasibility.session.SenderIdentity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun ExternalSessionDiscoveryLab(
    lifecycle: Lifecycle,
    probe: AudioProbeController,
    recordAudioGranted: StateFlow<Boolean>,
    expectedRoute: () -> String,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val runtime = remember(context, lifecycle, probe) {
        ExternalAttachmentRuntime(context = context, probe = probe, scope = scope, expectedRoute = expectedRoute)
    }
    val observer = remember(context, lifecycle, runtime) {
        ExternalSessionObserver(
            platform = AndroidExternalSessionPlatform(context = context),
            log = ::logExternalSessionEvent,
            elapsed = SystemClock::elapsedRealtime,
            onAnnouncement = runtime.attachment::onAnnouncement,
        )
    }
    DisposableEffect(lifecycle, observer) {
        val listener = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                context.stopService(Intent(context, FixtureCaptureService::class.java))
                runtime.attachment.observationEnded("activity_stopped")
                observer.stop("activity_stopped")
            }
        }
        lifecycle.addObserver(listener)
        onDispose {
            context.stopService(Intent(context, FixtureCaptureService::class.java))
            lifecycle.removeObserver(listener)
            runtime.attachment.observationEnded("panel_disposed")
            observer.stop("panel_disposed")
        }
    }
    val state by observer.state.collectAsState()
    val granted by recordAudioGranted.collectAsState()
    val time = remember {
        DateTimeFormatter
            .ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault())
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider()
        Text("External Session Discovery", style = MaterialTheme.typography.titleMedium)
        Text("Lab volume commands require separate operator authorization and independent applied-level verification.")
        FlowRow {
            listOf(8, 10, 14).forEach { level ->
                OutlinedButton(
                    onClick = {
                        context
                            .getSystemService(
                                AudioManager::class.java,
                            ).setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
                    },
                ) {
                    Text("Request media $level/25")
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.running) {
                OutlinedButton(
                    onClick = {
                        context.stopService(Intent(context, FixtureCaptureService::class.java))
                        runtime.attachment.observationEnded("observation_stopped")
                        observer.stop()
                    },
                ) {
                    Text("Stop observation")
                }
            } else {
                OutlinedButton(onClick = observer::start) {
                    Text("Start observation")
                }
            }
            OutlinedButton(
                onClick = {
                    runtime.attachment.clearSpotifyHistory()
                    observer.clear()
                },
                enabled = state.history.isNotEmpty(),
            ) {
                Text("Clear history")
            }
        }
        Text("Broadcast receiver · ${state.receiver.label}")
        Text("Playback callback · ${state.playback.label}")
        Text("Received OPEN ${state.openCount} · CLOSE ${state.closeCount}")
        if (state.running && state.snapshot.isNotEmpty()) {
            Text(
                state.snapshot
                    .take(3)
                    .joinToString(" · ") { "Usage ${it.usage}, content ${it.contentType}" },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.running) {
            ExternalAttachmentPanel(runtime = runtime, granted = granted)
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        if (state.history.isNotEmpty()) {
            Text("Recent events", style = MaterialTheme.typography.titleSmall)
            state.history.asReversed().forEach { note ->
                val timestamp = time.format(Instant.ofEpochMilli(note.receivedAtMs))
                val announcement = note.announcement
                if (announcement != null) {
                    Text(
                        "$timestamp · ${announcement.action.name} · ${announcement.result.name.readable()}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        "${announcement.reportedPackage ?: "Package unavailable"} · " +
                            "Session ${announcement.sessionId ?: "unavailable"} · ${announcement.delivery.name.readable()}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        announcement.identity.label +
                            (announcement.senderPackage?.let { " · $it" } ?: "") +
                            (announcement.senderUid?.let { " · UID $it" } ?: "") +
                            (announcement.contentType?.let { " · Content $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text(
                        "$timestamp · Public playback ${note.playbackSource.orEmpty().readable()} · ${note.playbackCount}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

private val ObservationRegistration.label: String
    get() =
        when (this) {
            ObservationRegistration.STOPPED -> "Stopped"
            ObservationRegistration.REGISTERED -> "Registered"
            ObservationRegistration.UNAVAILABLE -> "Unavailable"
        }

internal val SenderIdentity.label: String
    get() =
        when (this) {
            SenderIdentity.VERIFIED_MATCH -> "Delivery sender matches reported package"
            SenderIdentity.UNAVAILABLE -> "Sender identity unavailable"
            SenderIdentity.INCONSISTENT -> "Delivery sender differs from reported package"
        }

private fun String.readable(): String {
    return lowercase().replace('_', ' ')
}
