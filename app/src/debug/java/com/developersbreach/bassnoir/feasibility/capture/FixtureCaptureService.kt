package com.developersbreach.bassnoir.feasibility.capture

import android.Manifest
import android.R as AndroidR
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import com.developersbreach.bassnoir.feasibility.session.FixtureConsentClient
import com.developersbreach.bassnoir.feasibility.session.FixtureLease
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** Fixed-duration, fixture-only research recorder. No microphone AudioSource or fallback. */
class FixtureCaptureService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var worker: Thread? = null

    @Volatile private var stopping = false

    @Volatile private var reason = "deadline"

    override fun onBind(
        intent: Intent?,
    ): Nothing? {
        return null
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (worker != null || intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val lease = FixtureLease(
            sessionId = intent.getIntExtra("session", -1),
            uid = intent.getIntExtra("uid", -1),
            generation = intent.getStringExtra("generation") ?: "",
            amplitude = ToneAmplitude.FULL,
        )
        try {
            check(FixtureConsentClient(context = this).stillConsents(lease))
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel("fixture-capture", "Debug fixture measurement", NotificationManager.IMPORTANCE_LOW),
            )
            startForeground(
                721,
                Notification
                    .Builder(
                        this,
                        "fixture-capture",
                    ).setSmallIcon(AndroidR.drawable.ic_menu_info_details)
                    .setContentTitle("Fixture measurement · debug")
                    .setContentText("Fixture UID only · stops within 60 seconds")
                    .build(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
            @Suppress("DEPRECATION")
            val token = intent.getParcelableExtra<Intent>("token") ?: error("Missing projection consent")
            projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(
                intent.getIntExtra("result", Activity.RESULT_CANCELED),
                token,
            )
            projection!!.registerCallback(
                object : MediaProjection.Callback() {

                    override fun onStop() {
                        finish("projection_withdrawn")
                    }
                },
                handler,
            )
            val rate = intent.getIntExtra("rate", 48000)
            val encoding = intent.getIntExtra("encoding", AudioFormat.ENCODING_PCM_FLOAT)
            check(
                rate in listOf(44100, 48000) &&
                    encoding in listOf(AudioFormat.ENCODING_PCM_FLOAT, AudioFormat.ENCODING_PCM_16BIT),
            )
            val config = AudioPlaybackCaptureConfiguration
                .Builder(projection!!)
                .addMatchingUid(lease.uid)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .build()
            val start = SystemClock.elapsedRealtime()
            handler.postDelayed(
                {
                    finish(why = "deadline")
                },
                60_000,
            )
            worker = Thread(
                {
                    record(config = config, lease = lease, rate = rate, encoding = encoding, start = start)
                },
                "fixture-pcm",
            ).also { it.start() }
        } catch (e: RuntimeException) {
            Log.e("BassNoirCapture", "capture_rejected ${e.javaClass.simpleName}")
            finish(why = "initialization_failed")
        }
        return START_NOT_STICKY
    }

    private fun record(
        config: AudioPlaybackCaptureConfiguration,
        lease: FixtureLease,
        rate: Int,
        encoding: Int,
        start: Long,
    ) {
        val id = UUID.randomUUID().toString()
        val directory = File(noBackupFilesDir, "fixture-capture/$id").apply { mkdirs() }
        val ledger = CaptureAccounting()
        var recorder: AudioRecord? = null
        var nextCheck = 0L
        try {
            val format = AudioFormat
                .Builder()
                .setSampleRate(rate)
                .setEncoding(encoding)
                .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                .build()
            val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_STEREO, encoding)
            check(minimum > 0)
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                throw SecurityException("Playback capture permission unavailable")
            }
            recorder = AudioRecord
                .Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(maxOf(minimum * 4, rate))
                .setAudioPlaybackCaptureConfig(config)
                .build()
            check(recorder.state == AudioRecord.STATE_INITIALIZED)
            File(directory, "format.txt").writeText(
                "uid=${lease.uid} session=${lease.sessionId} rate=${recorder.sampleRate} channels=${recorder.channelCount} encoding=${recorder.audioFormat} requested_rate=$rate start_elapsed_ms=$start deadline_ms=60000\n",
            )
            Log.i(
                "BassNoirCapture",
                "capture_start id=$id uid=${lease.uid} rate=${recorder.sampleRate} channels=${recorder.channelCount} encoding=${recorder.audioFormat}",
            )
            recorder.startRecording()
            val floats = FloatArray(4096)
            val shorts = ShortArray(4096)
            val bytes = ByteBuffer
                .allocate(4096 * 4)
                .order(ByteOrder.LITTLE_ENDIAN)
            File(directory, "reads.csv").bufferedWriter().use { csv ->
                csv.write("elapsed_ns,samples,delivered_frames,timestamp_status,timestamp_frame,timestamp_ns\n")
                File(directory, "capture.pcm").outputStream().buffered().use { out ->
                    while (!stopping && SystemClock.elapsedRealtime() - start < 60_000) {
                        val now = SystemClock.elapsedRealtime()
                        if (now >= nextCheck) {
                            check(FixtureConsentClient(context = this).stillConsents(lease)) { "Fixture consent ended" }
                            nextCheck = now + 250
                        }
                        val count = if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            recorder.read(floats, 0, floats.size, AudioRecord.READ_NON_BLOCKING)
                        } else {
                            recorder.read(shorts, 0, shorts.size, AudioRecord.READ_NON_BLOCKING)
                        }
                        check(count >= 0) { "AudioRecord read $count" }
                        ledger.read(count, recorder.channelCount, SystemClock.elapsedRealtimeNanos())
                        if (count > 0) {
                            bytes.clear()
                            for (i in 0 until count) {
                                if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                    bytes.putFloat(floats[i])
                                } else {
                                    bytes.putShort(shorts[i])
                                }
                            }
                            out.write(bytes.array(), 0, bytes.position())
                            val ts = AudioTimestamp()
                            val status = recorder.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC)
                            csv.write(
                                "${SystemClock.elapsedRealtimeNanos()},$count,${ledger.frames},$status,${ts.framePosition},${ts.nanoTime}\n",
                            )
                        } else {
                            Thread.sleep(5)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            reason = "capture_error_${e.javaClass.simpleName}"
            Log.e("BassNoirCapture", "id=$id $reason ${e.message}")
        } finally {
            try {
                recorder?.stop()
            } catch (_: RuntimeException) {
            }
            recorder?.release()
            File(directory, "completion.txt").writeText(
                "reason=$reason frames=${ledger.frames} empty_reads=${ledger.emptyReads} max_read_gap_ns=${ledger.maxReadGapNs} elapsed_ms=${SystemClock.elapsedRealtime() - start} recorder_released=true\n",
            )
            Log.i("BassNoirCapture", "capture_end id=$id frames=${ledger.frames} reason=$reason recorder_released=true")
            handler.post {
                finish(why = reason)
            }
        }
    }

    private fun finish(
        why: String,
    ) {
        if (!stopping) {
            reason = why
            stopping = true
        }
        handler.removeCallbacksAndMessages(null)
        projection?.stop()
        projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        finish(why = "observation_shutdown")
        super.onDestroy()
    }
}
