package com.developersbreach.bassnoir.feature.compatibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.compatibility.screen.CompatibilityScreen

@Preview(name = "compat_overview", widthDp = 390, heightDp = 844)
@Composable
fun CompatibilityOverviewPreview() {
    CompatibilityScreen(com.developersbreach.bassnoir.production.domain.PlaybackState().toCompatibilityState(), back = {}, onEvent = {})
}
