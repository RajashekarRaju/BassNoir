package com.developersbreach.bassnoir.feasibility.ui

import android.app.Activity
import android.content.Intent
import android.media.AudioFormat
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.developersbreach.bassnoir.feasibility.capture.FixtureCaptureService
import com.developersbreach.bassnoir.feasibility.session.FixtureLease

@Composable
internal fun FixtureCapturePanel(
    lease: FixtureLease,
    granted: Boolean,
) {
    val context = LocalContext.current
    var rate by remember {
        mutableIntStateOf(48000)
    }
    var encoding by remember {
        mutableIntStateOf(AudioFormat.ENCODING_PCM_FLOAT)
    }
    var pending by remember {
        mutableStateOf<FixtureLease?>(null)
    }
    val current by rememberUpdatedState(lease)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val authorized = pending
        pending = null
        if (result.resultCode == Activity.RESULT_OK && result.data != null && authorized == current) {
            context.startForegroundService(
                Intent(context, FixtureCaptureService::class.java).apply {
                    putExtra("result", result.resultCode)
                    putExtra("token", result.data)
                    putExtra("uid", authorized!!.uid)
                    putExtra("session", authorized.sessionId)
                    putExtra("generation", authorized.generation)
                    putExtra("rate", rate)
                    putExtra("encoding", encoding)
                },
            )
        }
    }
    DisposableEffect(lease) {
        onDispose {
            context.stopService(Intent(context, FixtureCaptureService::class.java))
        }
    }
    Text("Fixture-only PCM capture · debug · maximum 60 seconds · $rate Hz / encoding $encoding")
    OutlinedButton(onClick = { rate = if (rate == 48000) 44100 else 48000 }) {
        Text("Toggle capture sample rate")
    }
    OutlinedButton(
        onClick = {
            encoding = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                AudioFormat.ENCODING_PCM_16BIT
            } else {
                AudioFormat.ENCODING_PCM_FLOAT
            }
        },
    ) {
        Text("Toggle float / PCM16 capture")
    }
    OutlinedButton(
        enabled = granted && pending == null,
        onClick = {
            pending = lease
            launcher.launch(
                context
                    .getSystemService(MediaProjectionManager::class.java)
                    .createScreenCaptureIntent(),
            )
        },
    ) {
        Text("Consent to fixture PCM capture")
    }
    OutlinedButton(
        onClick = {
            context.stopService(Intent(context, FixtureCaptureService::class.java))
        },
    ) {
        Text("Stop fixture PCM capture")
    }
}
