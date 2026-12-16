package com.developersbreach.bassnoir.feature.quicksettings.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsEvent
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsState
import com.developersbreach.bassnoir.feature.quicksettings.R

@Composable
fun QuickSettingsScreen(
    state: QuickSettingsState,
    back: () -> Unit,
    onEvent: (QuickSettingsEvent) -> Unit,
) {
    NoirSupportScreen(
        title = stringResource(R.string.quicksettings_title),
        backLabel = stringResource(R.string.quicksettings_back),
        onBack = back,
    ) {
        state.tileResult?.let {
            NoirNotice(message = it.resolve(), warning = false)
        }
        NoirSupportRibbon(dormant = true)
        NoirText(text = stringResource(R.string.quicksettings_headline), role = NoirTextRole.Headline)
        NoirText(text = stringResource(R.string.quicksettings_description), role = NoirTextRole.Body)
        NoirNotice(message = stringResource(R.string.quicksettings_gated), warning = false)
        NoirPrimaryButton(
            label = stringResource(R.string.quicksettings_add),
            onClick = {
                onEvent(QuickSettingsEvent.AddTile)
            },
            loading = state.adding,
        )
    }
}
