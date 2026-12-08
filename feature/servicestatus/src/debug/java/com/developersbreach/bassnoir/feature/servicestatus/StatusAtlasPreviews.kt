package com.developersbreach.bassnoir.feature.servicestatus

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.servicestatus.screen.ServiceStatusScreen
import com.developersbreach.bassnoir.production.backend.AtlasFixtures

@Composable
fun AtlasStatus(
    stateId: String,
) {
    ServiceStatusScreen(
        state = AtlasFixtures.modes
            .getValue(stateId.removePrefix("status_"))
            .toServiceStatus(),
        onEvent = {},
    )
}

@Preview(name = "status_active", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas0() {
    AtlasStatus(stateId = "status_active")
}

@Preview(name = "status_off", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas1() {
    AtlasStatus(stateId = "status_off")
}

@Preview(name = "status_starting", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas2() {
    AtlasStatus(stateId = "status_starting")
}

@Preview(name = "status_waiting", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas3() {
    AtlasStatus(stateId = "status_waiting")
}
