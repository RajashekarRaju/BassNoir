package com.developersbreach.bassnoir.feature.about.screen

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.navigation.NoirRoute
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.about.AboutState
import com.developersbreach.bassnoir.feature.about.AboutEvent
import com.developersbreach.bassnoir.feature.about.R

@Composable
fun AboutScreen(state: AboutState, back: () -> Unit, onEvent: (AboutEvent) -> Unit) {
    var licensesVisible by rememberSaveable { mutableStateOf(false) }
    NoirSupportScreen(stringResource(R.string.about_title), stringResource(R.string.about_back), back) {
        NoirText(stringResource(R.string.about_version, state.version.resolve()), NoirTextRole.Detail)
        NoirSupportRibbon()
        NoirText(stringResource(R.string.about_headline), NoirTextRole.Headline)
        NoirText(stringResource(R.string.about_description), NoirTextRole.Body)
        NoirText(stringResource(R.string.about_privacy), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirText(stringResource(R.string.about_privacy_description), NoirTextRole.Body)
        NoirText(stringResource(R.string.about_support), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirText(stringResource(R.string.about_support_description), NoirTextRole.Body)
        NoirText(stringResource(R.string.about_libraries), NoirTextRole.Detail, color = NoirColors.Violet)
        NoirText(stringResource(R.string.about_libraries_description), NoirTextRole.Body)
        NoirPrimaryButton(stringResource(R.string.about_licenses), { licensesVisible = !licensesVisible })
        if (licensesVisible) {
            NoirText(stringResource(R.string.about_license_notices_0), NoirTextRole.Detail)
            NoirText(stringResource(R.string.about_license_notices_1), NoirTextRole.Detail)
            NoirText(stringResource(R.string.about_license_notices_2), NoirTextRole.Detail)
            NoirText(stringResource(R.string.about_license_notices_3), NoirTextRole.Detail)
        }
        NoirPrimaryButton(stringResource(R.string.about_compatibility), { onEvent(AboutEvent.Navigate(NoirRoute.Compatibility)) })

    }
}
