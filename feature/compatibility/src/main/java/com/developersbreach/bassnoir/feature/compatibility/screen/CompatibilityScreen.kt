package com.developersbreach.bassnoir.feature.compatibility.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityEvent
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityState
import com.developersbreach.bassnoir.feature.compatibility.R

@Composable
fun CompatibilityScreen(
    state: CompatibilityState,
    back: () -> Unit,
    onEvent: (CompatibilityEvent) -> Unit,
) {
    NoirSupportScreen(
        title = stringResource(R.string.compatibility_title),
        backLabel = stringResource(R.string.compatibility_back),
        onBack = back,
    ) {
        NoirSupportRibbon(dormant = true)
        NoirText(
            text = stringResource(R.string.compatibility_current, state.status.resolve()),
            role = NoirTextRole.ScreenTitle,
        )
        NoirText(
            text = stringResource(R.string.compatibility_output, state.expectedRoute.resolve()),
            role = NoirTextRole.Body,
        )
        NoirText(text = stringResource(R.string.compatibility_headline), role = NoirTextRole.Headline)
        NoirText(text = stringResource(R.string.compatibility_description), role = NoirTextRole.Body)
        NoirNotice(message = stringResource(R.string.compatibility_gated), warning = true)
        NoirPrimaryButton(
            label = stringResource(R.string.compatibility_status),
            onClick = {
                onEvent(CompatibilityEvent.Navigate(destination = NoirRoute.ServiceStatus))
            },
        )
    }
}
