package com.developersbreach.bassnoir.feature.compatibility.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityState
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityEvent
import com.developersbreach.bassnoir.feature.compatibility.R

@Composable
fun CompatibilityScreen(state: CompatibilityState, back: () -> Unit, onEvent: (CompatibilityEvent) -> Unit) {
    NoirSupportScreen(stringResource(R.string.compatibility_title), stringResource(R.string.compatibility_back), back) {
        NoirSupportRibbon()
        NoirText(stringResource(R.string.compatibility_current, state.status.resolve()), NoirTextRole.Body)
        NoirText(stringResource(R.string.compatibility_output, state.expectedRoute.resolve()), NoirTextRole.Body)
        NoirText(stringResource(R.string.compatibility_headline), NoirTextRole.Headline)
        NoirText(stringResource(R.string.compatibility_description), NoirTextRole.Body)
        NoirNotice(stringResource(R.string.compatibility_gated), warning = true)
        NoirPrimaryButton(stringResource(R.string.compatibility_status), { onEvent(CompatibilityEvent.Navigate(NoirRoute.ServiceStatus)) })

    }
}
