package com.developersbreach.bassnoir.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.feature.home.components.DepthControl
import com.developersbreach.bassnoir.feature.home.components.SignalPath
import com.developersbreach.bassnoir.production.backend.AtlasFixtures

@Composable
fun AtlasHome(
    stateId: String,
) {
    when {
        stateId.startsWith("depth_") -> {
            val state = AtlasFixtures.depth
                .getValue(stateId)
                .toHomeState()
            NoirScreenSurface(dormant = !state.requested, motion = false) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    DepthControl(depth = state.depth, fixed = state.fixedDepth, active = state.requested, onChange = {})
                }
            }
        }

        stateId.startsWith("route_") -> {
            NoirScreenSurface(dormant = false, motion = false) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    SignalPath(
                        route = AtlasFixtures.routeStates
                            .getValue(stateId)
                            .toHomeState()
                            .route,
                        compact = false,
                    )
                }
            }
        }

        else -> {
            PreviewHomeSnapshot(state = AtlasFixtures.home.getValue(stateId))
        }
    }
}

@Preview(name = "home_starting", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas0() {
    AtlasHome(stateId = "home_starting")
}

@Preview(name = "home_waiting", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas1() {
    AtlasHome(stateId = "home_waiting")
}

@Preview(name = "home_blocked", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas2() {
    AtlasHome(stateId = "home_blocked")
}

@Preview(name = "home_interrupted", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas3() {
    AtlasHome(stateId = "home_interrupted")
}

@Preview(name = "home_route_unknown", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas4() {
    AtlasHome(stateId = "home_route_unknown")
}

@Preview(name = "home_route_multiple", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas5() {
    AtlasHome(stateId = "home_route_multiple")
}

@Preview(name = "depth_0", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas6() {
    AtlasHome(stateId = "depth_0")
}

@Preview(name = "depth_25", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas7() {
    AtlasHome(stateId = "depth_25")
}

@Preview(name = "depth_65", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas8() {
    AtlasHome(stateId = "depth_65")
}

@Preview(name = "depth_100", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas9() {
    AtlasHome(stateId = "depth_100")
}

@Preview(name = "depth_dormant", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas10() {
    AtlasHome(stateId = "depth_dormant")
}

@Preview(name = "depth_fixed", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas11() {
    AtlasHome(stateId = "depth_fixed")
}

@Preview(name = "route_speaker", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas12() {
    AtlasHome(stateId = "route_speaker")
}

@Preview(name = "route_headphones", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas13() {
    AtlasHome(stateId = "route_headphones")
}

@Preview(name = "route_earbuds", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas14() {
    AtlasHome(stateId = "route_earbuds")
}

@Preview(name = "route_bt_speaker", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas15() {
    AtlasHome(stateId = "route_bt_speaker")
}

@Preview(name = "route_wired", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas16() {
    AtlasHome(stateId = "route_wired")
}

@Preview(name = "route_usb", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas17() {
    AtlasHome(stateId = "route_usb")
}

@Preview(name = "route_bt_generic", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas18() {
    AtlasHome(stateId = "route_bt_generic")
}

@Preview(name = "route_long", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas19() {
    AtlasHome(stateId = "route_long")
}

@Preview(name = "route_unknown", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas20() {
    AtlasHome(stateId = "route_unknown")
}

@Preview(name = "route_multiple", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas21() {
    AtlasHome(stateId = "route_multiple")
}

@Preview(name = "route_other", widthDp = 390, heightDp = 780)
@Composable
private fun Atlas22() {
    AtlasHome(stateId = "route_other")
}
