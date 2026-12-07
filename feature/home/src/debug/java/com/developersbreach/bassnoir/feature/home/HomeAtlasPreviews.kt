package com.developersbreach.bassnoir.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.production.backend.AtlasFixtures
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.feature.home.components.*

@Composable
fun AtlasHome(stateId: String) {
    when {
        stateId.startsWith("depth_") -> {
            val state = AtlasFixtures.depth.getValue(stateId).toHomeState()
            NoirScreenSurface(dormant = !state.requested, motion = false) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    DepthControl(state.depth, state.fixedDepth, state.requested, {})
                }
            }
        }
        stateId.startsWith("route_") -> NoirScreenSurface(dormant = false, motion = false) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                SignalPath(AtlasFixtures.routeStates.getValue(stateId).toHomeState().route, compact = false)
            }
        }
        else -> PreviewHomeSnapshot(AtlasFixtures.home.getValue(stateId))
    }
}

@Preview(name = "home_starting", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas0() = AtlasHome("home_starting")

@Preview(name = "home_waiting", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas1() = AtlasHome("home_waiting")

@Preview(name = "home_blocked", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas2() = AtlasHome("home_blocked")

@Preview(name = "home_interrupted", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas3() = AtlasHome("home_interrupted")

@Preview(name = "home_route_unknown", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas4() = AtlasHome("home_route_unknown")

@Preview(name = "home_route_multiple", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas5() = AtlasHome("home_route_multiple")

@Preview(name = "depth_0", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas6() = AtlasHome("depth_0")

@Preview(name = "depth_25", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas7() = AtlasHome("depth_25")

@Preview(name = "depth_65", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas8() = AtlasHome("depth_65")

@Preview(name = "depth_100", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas9() = AtlasHome("depth_100")

@Preview(name = "depth_dormant", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas10() = AtlasHome("depth_dormant")

@Preview(name = "depth_fixed", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas11() = AtlasHome("depth_fixed")

@Preview(name = "route_speaker", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas12() = AtlasHome("route_speaker")

@Preview(name = "route_headphones", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas13() = AtlasHome("route_headphones")

@Preview(name = "route_earbuds", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas14() = AtlasHome("route_earbuds")

@Preview(name = "route_bt_speaker", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas15() = AtlasHome("route_bt_speaker")

@Preview(name = "route_wired", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas16() = AtlasHome("route_wired")

@Preview(name = "route_usb", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas17() = AtlasHome("route_usb")

@Preview(name = "route_bt_generic", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas18() = AtlasHome("route_bt_generic")

@Preview(name = "route_long", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas19() = AtlasHome("route_long")

@Preview(name = "route_unknown", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas20() = AtlasHome("route_unknown")

@Preview(name = "route_multiple", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas21() = AtlasHome("route_multiple")

@Preview(name = "route_other", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas22() = AtlasHome("route_other")
