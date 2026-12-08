package com.developersbreach.bassnoir.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirTheme
import com.developersbreach.bassnoir.feature.home.components.DepthControl
import com.developersbreach.bassnoir.feature.home.components.SignalPath
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import com.developersbreach.bassnoir.production.domain.ExpectedRoute.Kind

@Preview(name = "route_speaker", widthDp = 390)
@Composable
private fun RoutePhone() {
    PreviewRoute(route = ExpectedRoute.Output(kind = Kind.Phone, name = null, bluetooth = false))
}

@Preview(name = "route_headphones", widthDp = 390)
@Composable
private fun RouteBluetoothHeadphones() {
    PreviewRoute(route = ExpectedRoute.Output(kind = Kind.Headphones, name = "Sony WH-1000XM5", bluetooth = true))
}

@Preview(name = "route_earbuds", widthDp = 390)
@Composable
private fun RouteBluetoothEarbuds() {
    PreviewRoute(route = ExpectedRoute.Output(kind = Kind.Earbuds, name = "Galaxy Buds3 Pro", bluetooth = true))
}

@Preview(name = "route_bt_speaker", widthDp = 390)
@Composable
private fun RouteBluetoothSpeaker() {
    PreviewRoute(route = ExpectedRoute.Output(kind = Kind.Speaker, name = "JBL Flip 6", bluetooth = true))
}

@Preview(name = "route_wired", widthDp = 390)
@Composable
private fun RouteWiredHeadphones() {
    PreviewRoute(route = ExpectedRoute.Output(kind = Kind.Headphones, name = null, bluetooth = false))
}

@Preview(name = "route_usb", widthDp = 390)
@Composable
private fun RouteUsb() {
    PreviewRoute(route = ExpectedRoute.Output(kind = Kind.Usb, name = null, bluetooth = false))
}

@Preview(name = "route_unknown", widthDp = 390)
@Composable
private fun RouteUnknown() {
    PreviewRoute(route = ExpectedRoute.Unknown)
}

@Preview(name = "route_multiple", widthDp = 390)
@Composable
private fun RouteMultiple() {
    PreviewRoute(route = ExpectedRoute.Multiple)
}

@Composable
private fun PreviewRoute(
    route: ExpectedRoute,
) {
    NoirTheme {
        SignalPath(
            route = route.toSignalPath(),
            compact = false,
            modifier = Modifier
                .fillMaxWidth()
                .background(NoirColors.Background)
                .padding(horizontal = NoirSpacing.Content),
        )
    }
}

@Composable
fun PreviewSignalPath(
    route: ExpectedRoute,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    SignalPath(route = route.toSignalPath(), compact = compact, modifier = modifier)
}

@Composable
fun PreviewDepthControl(
    depth: Int,
    fixed: Boolean,
    active: Boolean,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    DepthControl(depth = depth, fixed = fixed, active = active, onChange = onChange, modifier = modifier)
}
