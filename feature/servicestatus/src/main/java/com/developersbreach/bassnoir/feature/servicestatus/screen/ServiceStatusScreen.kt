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
import com.developersbreach.bassnoir.core.designsystem.NoirBackButton
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirDivider
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.ui.R as CommonR
import com.developersbreach.bassnoir.core.ui.depthText
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.servicestatus.R
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusEvent
import com.developersbreach.bassnoir.feature.servicestatus.ServiceStatusState

@Composable
internal fun ServiceStatusScreen(
    state: ServiceStatusState,
    onEvent: (ServiceStatusEvent) -> Unit,
) {
    NoirScreenSurface(dormant = false, motion = false) {
        val backLabel = stringResource(R.string.navigate_back)
        Column(
            Modifier
                .widthIn(max = NoirSpacing.ContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoirSpacing.Content, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoirBackButton(label = backLabel) {
                    onEvent(ServiceStatusEvent.Back)
                }
                NoirText(
                    text = stringResource(CommonR.string.service_status),
                    role = NoirTextRole.ScreenTitle,
                    modifier = Modifier.semantics { heading() },
                )
            }
            NoirSupportRibbon()
            NoirText(
                text = state.status.resolve(),
                role = NoirTextRole.Hero,
                modifier = Modifier
                    .padding(top = NoirSpacing.Section, bottom = 8.dp)
                    .semantics { heading() },
            )
            state.attachmentAvailability?.let {
                NoirNotice(message = it.resolve(), warning = false)
            }
            state.preferenceFailure?.let {
                NoirNotice(message = it.resolve(), warning = true)
            }
            state.failure?.let {
                NoirNotice(message = it.resolve(), warning = true)
            }
            StatusFact(label = stringResource(R.string.status_request), value = state.request.resolve())
            StatusFact(
                label = stringResource(R.string.status_requested_depth),
                value = depthText(percent = state.requestedDepth),
            )
            if (state.showAppliedDepth) {
                val applied = state.appliedDepth?.let {
                    depthText(percent = it)
                }
                    ?: stringResource(R.string.status_applied_depth_unknown)
                StatusFact(label = stringResource(R.string.status_applied_depth), value = applied)
            }
            StatusFact(label = stringResource(R.string.status_attachment), value = state.attachment.resolve())
            StatusFact(label = stringResource(R.string.status_control), value = state.control.resolve())
            StatusFact(label = stringResource(R.string.status_native_enabled), value = state.nativeEnabled.resolve())
            NoirNotice(message = state.recovery.resolve(), warning = false)
            StatusFact(label = stringResource(R.string.status_expected_route), value = state.route.resolve())
            if (state.canDisable) {
                NoirPrimaryButton(
                    label = stringResource(R.string.status_disable),
                    onClick = {
                        onEvent(ServiceStatusEvent.DisableRequest)
                    },
                    modifier = Modifier.padding(top = NoirSpacing.Section),
                )
            }
        }
    }
}

@Composable
private fun StatusFact(
    label: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        NoirText(text = label, role = NoirTextRole.Body, modifier = Modifier.weight(1f), color = NoirColors.Muted)
        NoirText(
            text = value,
            role = NoirTextRole.Body,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
    }
    NoirDivider()
}
