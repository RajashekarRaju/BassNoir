package com.developersbreach.bassnoir.feature.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.about.screen.AboutScreen

@Preview(name = "about", widthDp = 390, heightDp = 844)
@Composable
fun AboutScreenPreview() {
    AboutScreen(state = AboutMetadata(version = null).toAboutState(), back = {}, onEvent = {})
}
