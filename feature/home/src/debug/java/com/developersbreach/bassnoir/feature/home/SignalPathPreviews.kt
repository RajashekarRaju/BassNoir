package com.developersbreach.bassnoir.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.ExpectedRoute.Kind
import com.developersbreach.bassnoir.feature.home.components.SignalPath
import com.developersbreach.bassnoir.feature.home.components.DepthControl
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirTheme

@Preview(name = "route_speaker", widthDp = 390)
@Composable
private fun RoutePhone() = PreviewRoute(ExpectedRoute.Output(Kind.Phone, null, false))

@Preview(name = "route_headphones", widthDp = 390)
@Composable
private fun RouteBluetoothHeadphones() = PreviewRoute(ExpectedRoute.Output(Kind.Headphones, "Sony WH-1000XM5", true))

@Preview(name = "route_earbuds", widthDp = 390)
@Composable
private fun RouteBluetoothEarbuds() = PreviewRoute(ExpectedRoute.Output(Kind.Earbuds, "Galaxy Buds3 Pro", true))

@Preview(name = "route_bt_speaker", widthDp = 390)
@Composable
private fun RouteBluetoothSpeaker() = PreviewRoute(ExpectedRoute.Output(Kind.Speaker, "JBL Flip 6", true))

@Preview(name = "route_wired", widthDp = 390)
@Composable
private fun RouteWiredHeadphones() = PreviewRoute(ExpectedRoute.Output(Kind.Headphones, null, false))

@Preview(name = "route_usb", widthDp = 390)
@Composable
private fun RouteUsb() = PreviewRoute(ExpectedRoute.Output(Kind.Usb, null, false))

@Preview(name = "route_unknown", widthDp = 390)
@Composable
private fun RouteUnknown() = PreviewRoute(ExpectedRoute.Unknown)

@Preview(name = "route_multiple", widthDp = 390)
@Composable
private fun RouteMultiple() = PreviewRoute(ExpectedRoute.Multiple)

@Composable
private fun PreviewRoute(route: ExpectedRoute) {
    NoirTheme {
        SignalPath(
            route.toSignalPath(), compact = false,
            modifier = Modifier.fillMaxWidth().background(NoirColors.Background)
                .padding(horizontal = NoirSpacing.Content),
        )
    }
}

@Composable
fun PreviewSignalPath(route: ExpectedRoute, compact: Boolean, modifier: Modifier = Modifier) {
    SignalPath(route.toSignalPath(), compact, modifier)
}

@Composable
fun PreviewDepthControl(depth: Int, fixed: Boolean, active: Boolean, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    DepthControl(depth, fixed, active, onChange, modifier)
}
