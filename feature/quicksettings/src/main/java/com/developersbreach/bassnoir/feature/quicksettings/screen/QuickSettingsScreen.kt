package com.developersbreach.bassnoir.feature.quicksettings.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsState
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsEvent
import com.developersbreach.bassnoir.feature.quicksettings.R

@Composable
fun QuickSettingsScreen(state: QuickSettingsState, back: () -> Unit, onEvent: (QuickSettingsEvent) -> Unit) {
    NoirSupportScreen(stringResource(R.string.quicksettings_title), stringResource(R.string.quicksettings_back), back) {
        state.tileResult?.let { NoirNotice(it.resolve(), warning = false) }
        NoirPrimaryButton(stringResource(R.string.quicksettings_add), { onEvent(QuickSettingsEvent.AddTile) }, enabled = !state.adding)
        NoirSupportRibbon()
        NoirText(stringResource(R.string.quicksettings_headline), NoirTextRole.Headline)
        NoirText(stringResource(R.string.quicksettings_description), NoirTextRole.Body)
        NoirNotice(stringResource(R.string.quicksettings_gated), warning = false)

    }
}
