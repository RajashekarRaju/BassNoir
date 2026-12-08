package com.developersbreach.bassnoir.production.system

import android.media.AudioDeviceInfo
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpectedMediaOutputMapperTest {

    @Test
    fun multipleAndUnknownNeverChooseAnArbitraryConnectedDevice() {
        assertEquals(ExpectedRoute.Unknown, emptyList<ObservedOutput>().toExpectedRoute("Pixel"))
        assertEquals(
            ExpectedRoute.Multiple,
            listOf(
                ObservedOutput(type = 2, name = null),
                ObservedOutput(type = 8, name = null),
            ).toExpectedRoute("Pixel"),
        )
    }

    @Test
    fun bluetoothTypeDoesNotGuessProductSubtypeAndGenericDeviceNamesAreFiltered() {
        val route = listOf(
            ObservedOutput(type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, name = "JBL Flip 6"),
        ).toExpectedRoute("Pixel") as ExpectedRoute.Output
        assertEquals(ExpectedRoute.Kind.Other, route.kind)
        assertTrue(route.bluetooth)
        assertEquals("JBL Flip 6", route.name)
        val explicitSpeaker = listOf(
            ObservedOutput(type = AudioDeviceInfo.TYPE_BLE_SPEAKER, name = null),
        ).toExpectedRoute("Pixel") as ExpectedRoute.Output
        assertEquals(ExpectedRoute.Kind.Speaker, explicitSpeaker.kind)
        assertTrue(explicitSpeaker.bluetooth)
        val usb = listOf(
            ObservedOutput(type = AudioDeviceInfo.TYPE_USB_HEADSET, name = "Pixel"),
        ).toExpectedRoute("Pixel") as ExpectedRoute.Output
        assertEquals(ExpectedRoute.Kind.Usb, usb.kind)
        assertNull(usb.name)
    }
}
