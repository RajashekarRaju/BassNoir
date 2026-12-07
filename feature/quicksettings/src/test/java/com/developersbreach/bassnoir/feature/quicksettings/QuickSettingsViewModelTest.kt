package com.developersbreach.bassnoir.feature.quicksettings
import org.junit.Assert.*
import org.junit.Test
class QuickSettingsViewModelTest {
    @Test fun installationIsNeverAssumedBeforeAndroidReturnsAResult() {
        val model = QuickSettingsViewModel()
        model.onEvent(QuickSettingsEvent.AddTile)
        assertTrue(model.state.value.adding)
        for (result in TileAddResult.entries) {
            model.onEvent(QuickSettingsEvent.TileResult(result))
            assertFalse(model.state.value.adding)
            assertEquals(result.message(), model.state.value.tileResult)
        }
        assertNotEquals(TileAddResult.Added.message(), TileAddResult.NotAdded.message())
        assertNotEquals(TileAddResult.Added.message(), TileAddResult.Failed.message())
    }
}
