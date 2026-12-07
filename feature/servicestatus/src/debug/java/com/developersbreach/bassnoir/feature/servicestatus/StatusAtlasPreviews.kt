package com.developersbreach.bassnoir.feature.servicestatus
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.production.backend.AtlasFixtures
import com.developersbreach.bassnoir.feature.servicestatus.screen.ServiceStatusScreen

@Composable
fun AtlasStatus(stateId: String) = ServiceStatusScreen(AtlasFixtures.modes.getValue(stateId.removePrefix("status_")).toServiceStatus(), {})

@Preview(name = "status_active", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas0() = AtlasStatus("status_active")

@Preview(name = "status_off", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas1() = AtlasStatus("status_off")

@Preview(name = "status_starting", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas2() = AtlasStatus("status_starting")

@Preview(name = "status_waiting", widthDp = 390, heightDp = 844)
@Composable
private fun StatusAtlas3() = AtlasStatus("status_waiting")
