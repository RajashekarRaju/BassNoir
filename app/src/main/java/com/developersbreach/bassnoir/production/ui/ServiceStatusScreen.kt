package com.developersbreach.bassnoir.production.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.production.domain.Availability
import com.developersbreach.bassnoir.production.domain.PlaybackFailure
import com.developersbreach.bassnoir.production.domain.PlaybackIntent
import com.developersbreach.bassnoir.production.domain.PlaybackRequest
import com.developersbreach.bassnoir.production.domain.PlaybackState
import com.developersbreach.bassnoir.production.domain.PlaybackStatus
import com.developersbreach.bassnoir.production.ui.components.displayName
import com.developersbreach.bassnoir.production.ui.theme.NoirColors
import com.developersbreach.bassnoir.production.ui.theme.NoirSpacing

@Composable
internal fun ServiceStatusScreen(state: PlaybackState, dispatch: (PlaybackIntent) -> Unit, back: () -> Unit) {
    val backLabel = stringResource(R.string.navigate_back)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(
        Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = NoirSpacing.Content, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(back, modifier = Modifier.size(NoirSpacing.Target).semantics { contentDescription = backLabel }) {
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
            Text(stringResource(R.string.service_status), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() })
        }
        Text(
            stringResource(state.status.labelResource()),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = NoirSpacing.Section, bottom = 8.dp).semantics { heading() },
        )
        val explanation = when (state.processing.availability) {
            Availability.Unavailable -> R.string.backend_unavailable
            Availability.Unsupported -> R.string.backend_unsupported
            else -> null
        }
        explanation?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodyLarge, color = NoirColors.Muted)
        }
        state.processing.failure?.let {
            val failure = when (it) {
                PlaybackFailure.AttachFailed -> R.string.failure_attach
                PlaybackFailure.ControlLost -> R.string.failure_control
                PlaybackFailure.ServiceFailed -> R.string.failure_service
                PlaybackFailure.DepthWriteFailed -> R.string.failure_depth
                PlaybackFailure.ReleaseFailed -> R.string.failure_release
            }
            Text(stringResource(failure), style = MaterialTheme.typography.bodyLarge, color = NoirColors.Warning)
        }
        StatusFact(
            stringResource(R.string.status_request),
            stringResource(if (state.request == PlaybackRequest.Awakened) R.string.status_awakened else R.string.status_dormant),
        )
        StatusFact(stringResource(R.string.status_requested_depth), stringResource(R.string.depth_percent, state.requestedDepth))
        StatusFact(stringResource(R.string.status_expected_route), state.expectedRoute.displayName())
        if (state.request == PlaybackRequest.Awakened) {
            if (state.status == PlaybackStatus.Interrupted ||
                (state.status == PlaybackStatus.Unavailable && state.processing.availability == Availability.Available)
            ) {
                Button(onClick = { dispatch(PlaybackIntent.Retry) }, modifier = Modifier.padding(top = NoirSpacing.Section),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.status_retry))
                }
            }
            Button(
                onClick = { dispatch(PlaybackIntent.Toggle) },
                modifier = Modifier.padding(top = NoirSpacing.Section),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.status_disable))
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
