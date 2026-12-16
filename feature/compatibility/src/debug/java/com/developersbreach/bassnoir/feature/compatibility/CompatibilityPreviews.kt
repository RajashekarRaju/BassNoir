package com.developersbreach.bassnoir.feature.compatibility

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.compatibility.screen.CompatibilityScreen
import com.developersbreach.bassnoir.production.domain.PlaybackState

@Preview(name = "compat_overview", widthDp = 390, heightDp = 844)
@Composable
fun CompatibilityOverviewPreview() {
    CompatibilityScreen(
        state = PlaybackState()
            .toCompatibilityState(),
        back = {},
        onEvent = {},
    )
}
