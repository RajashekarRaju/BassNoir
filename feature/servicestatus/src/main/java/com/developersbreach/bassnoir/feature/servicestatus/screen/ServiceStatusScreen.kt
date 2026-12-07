package com.developersbreach.bassnoir.feature.servicestatus.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.feature.servicestatus.R

import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirBackButton
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.designsystem.NoirDivider
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.ui.depthText
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusEvent
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusState
import com.developersbreach.bassnoir.core.ui.R as CommonR

@Composable
internal fun ServiceStatusScreen(state: ServiceStatusState, onEvent: (ServiceStatusEvent) -> Unit) {
    NoirScreenSurface(dormant = false, motion = false) {
        val backLabel = stringResource(R.string.navigate_back)
        Column(
            Modifier.widthIn(max = NoirSpacing.ContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = NoirSpacing.Content, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoirBackButton(backLabel) { onEvent(ServiceStatusEvent.Back) }
                NoirText(stringResource(CommonR.string.service_status), NoirTextRole.ScreenTitle,
                    modifier = Modifier.semantics { heading() })
            }
            com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon()
            NoirText(
                state.status.resolve(),
                NoirTextRole.Hero,
                modifier = Modifier.padding(top = NoirSpacing.Section, bottom = 8.dp).semantics { heading() },
            )
            state.attachmentAvailability?.let { NoirNotice(it.resolve(), warning = false) }
            state.preferenceFailure?.let { NoirNotice(it.resolve(), warning = true) }
            state.failure?.let { NoirNotice(it.resolve(), warning = true) }
            StatusFact(stringResource(R.string.status_request), state.request.resolve())
            StatusFact(stringResource(R.string.status_requested_depth), depthText(state.requestedDepth))
            if (state.showAppliedDepth) {
                val applied = state.appliedDepth?.let { depthText(it) }
                    ?: stringResource(R.string.status_applied_depth_unknown)
                StatusFact(stringResource(R.string.status_applied_depth), applied)
            }
            StatusFact(stringResource(R.string.status_attachment), state.attachment.resolve())
            StatusFact(stringResource(R.string.status_control), state.control.resolve())
            StatusFact(stringResource(R.string.status_native_enabled), state.nativeEnabled.resolve())
            NoirNotice(state.recovery.resolve(), warning = false)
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
        NoirText(label, NoirTextRole.Body, Modifier.weight(1f), color = NoirColors.Muted)
        NoirText(value, NoirTextRole.Body, Modifier.weight(1f).padding(start = 12.dp))
    }
    NoirDivider()
}
