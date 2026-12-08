package com.developersbreach.bassnoir.feature.notifications

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.notifications.screen.NotificationsScreen

@Preview(name = "settings_notifications", widthDp = 390, heightDp = 844)
@Composable
fun NotificationsSettingsPreview() {
    NotificationsScreen(state = NotificationsState(loading = false), back = {}, onEvent = {})
}
