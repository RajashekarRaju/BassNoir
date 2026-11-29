package com.developersbreach.bassnoir.feature.servicestatus.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.feature.servicestatus.R

import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirIconButton
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.ui.requestedDepthText
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusEvent
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusState
import com.developersbreach.bassnoir.core.ui.R as CommonR

@Composable
internal fun ServiceStatusScreen(state: ServiceStatusState, onEvent: (ServiceStatusEvent) -> Unit) {
    NoirScreenSurface(dormant = false, motion = false) {
        val backLabel = stringResource(R.string.navigate_back)
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = NoirSpacing.Content, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoirIconButton(backLabel, onClick = { onEvent(ServiceStatusEvent.Back) }) {
                    Canvas(Modifier.size(22.dp)) {
                        val start = if (isRtl) size.width * .8f else size.width * .2f
                        val end = size.width - start
                        val elbow = size.width * .5f
                        val tip = Offset(start, center.y)
                        drawLine(NoirColors.Muted, tip, Offset(end, center.y), 1.5.dp.toPx())
                        drawLine(NoirColors.Muted, tip, Offset(elbow, size.height * .2f), 1.5.dp.toPx())
                        drawLine(NoirColors.Muted, tip, Offset(elbow, size.height * .8f), 1.5.dp.toPx())
                    }
                }
                Text(stringResource(CommonR.string.service_status), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() })
            }
            Text(
                state.status.resolve(),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = NoirSpacing.Section, bottom = 8.dp).semantics { heading() },
            )
            state.attachmentAvailability?.let { NoirNotice(it.resolve(), warning = false) }
            state.failure?.let { NoirNotice(it.resolve(), warning = true) }
            StatusFact(stringResource(R.string.status_request), state.request.resolve())
            StatusFact(stringResource(R.string.status_requested_depth), requestedDepthText(state.requestedDepth))
            if (state.showAppliedDepth) {
                val applied = state.appliedDepth?.let { requestedDepthText(it) }
                    ?: stringResource(R.string.status_applied_depth_unknown)
                StatusFact(stringResource(R.string.status_applied_depth), applied)
            }
            StatusFact(stringResource(R.string.status_expected_route), state.route.resolve())
            if (state.canDisable) {
                NoirPrimaryButton(
                    label = stringResource(R.string.status_disable),
                    onClick = { onEvent(ServiceStatusEvent.DisableRequest) },
                    modifier = Modifier.padding(top = NoirSpacing.Section),
                )
            }
        }
    }
}

@Composable
private fun StatusFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Text(label, Modifier.weight(1f), color = NoirColors.Muted, style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
    HorizontalDivider(color = NoirColors.Line)
}
