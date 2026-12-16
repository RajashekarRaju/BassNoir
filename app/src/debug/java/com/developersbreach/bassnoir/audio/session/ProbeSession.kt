package com.developersbreach.bassnoir.audio.session

import android.media.AudioDeviceInfo
import com.developersbreach.bassnoir.audio.engine.ProbeEngine

internal enum class ProbeMode(
    val label: String,
) {
    OWNED("App-owned session"),
    EXTERNAL("External session"),
    GLOBAL("Global session 0 (experimental)"),
}

internal fun ProbeEngine.supports(
    mode: ProbeMode,
): Boolean {
    return mode != ProbeMode.EXTERNAL || this == ProbeEngine.BASS_BOOST
}

internal data class SpectrumTarget(
    val sessionId: Int,
    val compareGlobal: Boolean,
)

internal fun AudioDeviceInfo.diagRoute(): String {
    val kind = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "earpiece"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "bluetooth_a2dp"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "bluetooth_sco"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "ble_headset"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "ble_speaker"
        AudioDeviceInfo.TYPE_BLE_BROADCAST -> "ble_broadcast"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "wired"
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "usb"
        else -> "other"
    }
    return "$kind:type=$type:id=$id"
}
