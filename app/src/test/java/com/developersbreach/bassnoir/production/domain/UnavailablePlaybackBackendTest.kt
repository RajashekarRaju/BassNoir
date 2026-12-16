package com.developersbreach.bassnoir.production.domain

import com.developersbreach.bassnoir.production.backend.UnavailablePlaybackBackend
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnavailablePlaybackBackendTest {

    @Test
    fun unavailableRuntimeKeepsRequestDistinctFromNativeState() {
        runTest {
            val store = PlaybackStore(backend = UnavailablePlaybackBackend(), scope = backgroundScope)
            assertEquals(PlaybackStatus.Dormant, store.state.value.status)

            store.dispatch(PlaybackIntent.SetDepth(depth = 120))
            store.dispatch(PlaybackIntent.Toggle)
            runCurrent()

            with(store.state.value) {
                assertEquals(PlaybackRequest.Awakened, request)
                assertEquals(100, requestedDepth)
                assertEquals(PlaybackStatus.Unavailable, status)
                assertEquals(Attachment.Detached, processing.attachment)
                assertEquals(NativeControl.Unknown, processing.control)
                assertEquals(NativeEnabled.Disabled, processing.enabled)
                assertNull(processing.actualDepth)
            }
        }
    }
}
