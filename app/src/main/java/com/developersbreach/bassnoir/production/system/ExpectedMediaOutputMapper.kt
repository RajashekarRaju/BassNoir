package com.developersbreach.bassnoir.production.system

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import com.developersbreach.bassnoir.production.domain.ExpectedRoute

internal data class ObservedOutput(
    val type: Int,
    val name: String?,
)

internal fun List<ObservedOutput>.toExpectedRoute(
    model: String,
): ExpectedRoute {
    return when (size) {
        0 -> ExpectedRoute.Unknown
        1 -> single().toExpectedRoute(model)
        else -> ExpectedRoute.Multiple
    }
}

// Device type constants are inlined; no newer runtime method is called here.
@SuppressLint("InlinedApi")
private fun ObservedOutput.toExpectedRoute(
    model: String,
): ExpectedRoute {
    val bluetooth = type in
        setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST,
        )
    val kind = when (type) {
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> ExpectedRoute.Kind.Speaker

        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> ExpectedRoute.Kind.Phone

        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> ExpectedRoute.Kind.Headphones

        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        -> ExpectedRoute.Kind.Usb

        else -> ExpectedRoute.Kind.Other
    }
    val meaningfulName = name?.trim()?.takeIf {
        it.isNotBlank() && !it.equals(model, true)
    }
    return ExpectedRoute.Output(
        kind = kind,
        name = if (kind == ExpectedRoute.Kind.Phone) null else meaningfulName,
        bluetooth = bluetooth,
    )
}
