package com.developersbreach.bassnoir.production.system
import android.media.AudioDeviceInfo
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import org.junit.Assert.*
import org.junit.Test
class ExpectedMediaOutputMapperTest {
    @Test fun multipleAndUnknownNeverChooseAnArbitraryConnectedDevice() {
        assertEquals(ExpectedRoute.Unknown, emptyList<ObservedOutput>().toExpectedRoute("Pixel"))
        assertEquals(ExpectedRoute.Multiple, listOf(ObservedOutput(2, null), ObservedOutput(8, null)).toExpectedRoute("Pixel"))
    }
    @Test fun bluetoothTypeDoesNotGuessProductSubtypeAndGenericDeviceNamesAreFiltered() {
        val route = listOf(ObservedOutput(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "JBL Flip 6")).toExpectedRoute("Pixel") as ExpectedRoute.Output
        assertEquals(ExpectedRoute.Kind.Other, route.kind)
        assertTrue(route.bluetooth)
        assertEquals("JBL Flip 6", route.name)
        val explicitSpeaker = listOf(ObservedOutput(AudioDeviceInfo.TYPE_BLE_SPEAKER, null)).toExpectedRoute("Pixel") as ExpectedRoute.Output
        assertEquals(ExpectedRoute.Kind.Speaker, explicitSpeaker.kind)
        assertTrue(explicitSpeaker.bluetooth)
        val usb = listOf(ObservedOutput(AudioDeviceInfo.TYPE_USB_HEADSET, "Pixel")).toExpectedRoute("Pixel") as ExpectedRoute.Output
        assertEquals(ExpectedRoute.Kind.Usb, usb.kind)
        assertNull(usb.name)
    }
}
