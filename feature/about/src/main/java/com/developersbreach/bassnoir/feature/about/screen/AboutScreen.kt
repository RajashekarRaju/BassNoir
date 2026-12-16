package com.developersbreach.bassnoir.feature.about.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.core.designsystem.NoirDialog
import com.developersbreach.bassnoir.core.designsystem.NoirSecondaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSectionHeading
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon
import com.developersbreach.bassnoir.core.designsystem.NoirSupportScreen
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.designsystem.R as NoirR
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
        contentSpacing = NoirSpacing.ControlPadding,
    ) {
        NoirSupportRibbon(wide = true)
        NoirText(text = stringResource(R.string.about_headline), role = NoirTextRole.Headline)
        NoirText(text = stringResource(R.string.about_description), role = NoirTextRole.Body)
        NoirText(text = stringResource(R.string.about_version, state.version.resolve()), role = NoirTextRole.Detail)
        NoirSectionHeading(title = stringResource(R.string.about_privacy))
        NoirText(text = stringResource(R.string.about_privacy_description), role = NoirTextRole.Body)
        NoirSectionHeading(title = stringResource(R.string.about_support))
        NoirText(text = stringResource(R.string.about_support_description), role = NoirTextRole.Body)
        NoirSectionHeading(title = stringResource(R.string.about_libraries))
        NoirText(text = stringResource(R.string.about_libraries_description), role = NoirTextRole.Body)
        NoirSecondaryButton(
            label = stringResource(R.string.about_licenses),
            onClick = { licensesVisible = true },
        )
        if (licensesVisible) {
            NoirDialog(title = stringResource(R.string.about_licenses), onDismiss = { licensesVisible = false }) {
                Column(Modifier.heightIn(max = 320.dp).weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    NoirText(text = stringResource(R.string.about_license_notices_0), role = NoirTextRole.Detail)
                    NoirText(text = stringResource(R.string.about_license_notices_1), role = NoirTextRole.Detail)
                    NoirText(text = stringResource(R.string.about_license_notices_2), role = NoirTextRole.Detail)
                    NoirText(text = stringResource(R.string.about_license_notices_3), role = NoirTextRole.Detail)
                    val resources = LocalContext.current.resources
                    val fontLicenses = remember(resources) {
                        listOf(NoirR.raw.noir_audiowide_license, NoirR.raw.noir_comfortaa_license).map { id ->
                            resources.openRawResource(id).bufferedReader().use { it.readText() }
                        }
                    }
                    fontLicenses.forEach { license -> NoirText(text = license, role = NoirTextRole.Detail) }
                }
                NoirSecondaryButton(label = stringResource(R.string.about_close), onClick = { licensesVisible = false })
            }
        }
        NoirSecondaryButton(
            label = stringResource(R.string.about_compatibility),
            onClick = {
                onEvent(AboutEvent.Navigate(destination = NoirRoute.Compatibility))
            },
        )
    }
}
