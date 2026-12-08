package com.developersbreach.bassnoir.feature.about.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.NoirColors
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.about.AboutEvent
import com.developersbreach.bassnoir.feature.about.AboutState
import com.developersbreach.bassnoir.feature.about.R

@Composable
fun AboutScreen(
    state: AboutState,
    back: () -> Unit,
    onEvent: (AboutEvent) -> Unit,
) {
    var licensesVisible by rememberSaveable {
        mutableStateOf(false)
    }
    NoirSupportScreen(
        title = stringResource(R.string.about_title),
        backLabel = stringResource(R.string.about_back),
        onBack = back,
    ) {
        NoirText(text = stringResource(R.string.about_version, state.version.resolve()), role = NoirTextRole.Detail)
        NoirSupportRibbon()
        NoirText(text = stringResource(R.string.about_headline), role = NoirTextRole.Headline)
        NoirText(text = stringResource(R.string.about_description), role = NoirTextRole.Body)
        NoirText(text = stringResource(R.string.about_privacy), role = NoirTextRole.Detail, color = NoirColors.Violet)
        NoirText(text = stringResource(R.string.about_privacy_description), role = NoirTextRole.Body)
        NoirText(text = stringResource(R.string.about_support), role = NoirTextRole.Detail, color = NoirColors.Violet)
        NoirText(text = stringResource(R.string.about_support_description), role = NoirTextRole.Body)
        NoirText(text = stringResource(R.string.about_libraries), role = NoirTextRole.Detail, color = NoirColors.Violet)
        NoirText(text = stringResource(R.string.about_libraries_description), role = NoirTextRole.Body)
        NoirPrimaryButton(
            label = stringResource(R.string.about_licenses),
            onClick = { licensesVisible = !licensesVisible },
        )
        if (licensesVisible) {
            NoirText(text = stringResource(R.string.about_license_notices_0), role = NoirTextRole.Detail)
            NoirText(text = stringResource(R.string.about_license_notices_1), role = NoirTextRole.Detail)
            NoirText(text = stringResource(R.string.about_license_notices_2), role = NoirTextRole.Detail)
            NoirText(text = stringResource(R.string.about_license_notices_3), role = NoirTextRole.Detail)
        }
        NoirPrimaryButton(
            label = stringResource(R.string.about_compatibility),
            onClick = {
                onEvent(AboutEvent.Navigate(destination = NoirRoute.Compatibility))
            },
        )
    }
}
