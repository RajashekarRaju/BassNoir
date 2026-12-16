package com.developersbreach.bassnoir.preview

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.core.designsystem.NoirCheckbox
import com.developersbreach.bassnoir.core.designsystem.NoirChoiceChip
import com.developersbreach.bassnoir.core.designsystem.NoirDialog
import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirProgress
import com.developersbreach.bassnoir.core.designsystem.NoirRadio
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.core.designsystem.NoirSecondaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSettingRow
import com.developersbreach.bassnoir.core.designsystem.NoirSettingSwitch
import com.developersbreach.bassnoir.core.designsystem.NoirSnackbar
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirToolbar

@Preview(name = "Buttons and switches", widthDp = 390, heightDp = 844)
@Composable
internal fun NoirActionsPreview() {
    var switched by remember { mutableStateOf(true) }
    val label = stringResource(R.string.component_gallery_action)
    NoirComponentSurface {
        NoirPrimaryButton(label = label, onClick = {}, modifier = Modifier.fillMaxWidth())
        NoirSecondaryButton(label = label, onClick = {}, modifier = Modifier.fillMaxWidth())
        NoirPrimaryButton(label = label, onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        NoirPrimaryButton(
            label = stringResource(R.string.component_gallery_loading),
            onClick = {},
            loading = true,
            modifier = Modifier.fillMaxWidth(),
        )
        NoirSettingSwitch(
            title = stringResource(R.string.component_gallery_switch),
            description = stringResource(R.string.component_gallery_interaction),
            checked = switched,
            icon = NoirIcons.Bell,
            showDivider = true,
            onChange = { switched = it },
        )
        NoirSettingSwitch(
            title = stringResource(R.string.component_gallery_switch_off),
            description = "",
            checked = false,
            showDivider = true,
            onChange = {},
        )
        NoirSettingSwitch(
            title = stringResource(R.string.component_gallery_switch_disabled),
            description = "",
            checked = true,
            enabled = false,
            showDivider = true,
            onChange = {},
        )
        NoirSettingRow(
            title = label,
            description = stringResource(R.string.component_gallery_interaction),
            onClick = {},
            icon = NoirIcons.Info,
        )
    }
}

@Preview(name = "Focused and pressed", widthDp = 390, heightDp = 400)
@Composable
internal fun NoirInteractionPreview() {
    NoirComponentSurface {
        val focus = remember { MutableInteractionSource() }
        val press = remember { MutableInteractionSource() }
        LaunchedEffect(focus, press) {
            focus.emit(FocusInteraction.Focus())
            press.emit(PressInteraction.Press(Offset.Zero))
        }
        NoirPrimaryButton(
            label = stringResource(R.string.component_gallery_focused),
            onClick = {},
            interactionSource = focus,
        )
        NoirPrimaryButton(
            label = stringResource(R.string.component_gallery_pressed),
            onClick = {},
            interactionSource = press,
        )
    }
}

@Preview(name = "Selection and feedback", widthDp = 390, heightDp = 844)
@Composable
internal fun NoirFeedbackPreview() {
    val label = stringResource(R.string.component_gallery_action)
    var dialog by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(true) }
    NoirComponentSurface {
        Row {
            NoirCheckbox(checked = checked, onChange = { checked = it })
            NoirCheckbox(checked = false, enabled = false, onChange = {})
            NoirRadio(selected = selected, onClick = { selected = !selected })
            NoirRadio(selected = false, enabled = false, onClick = {})
        }
        NoirChoiceChip(label = label, selected = selected, onClick = { selected = !selected })
        NoirChoiceChip(label = label, selected = false, enabled = false, onClick = {})
        NoirProgress(progress = .65f)
        NoirNotice(message = stringResource(R.string.component_gallery_warning), warning = true)
        NoirSnackbar(message = stringResource(R.string.component_gallery_information))
        NoirSecondaryButton(label = stringResource(R.string.component_gallery_dialog), onClick = { dialog = true })
        if (dialog) {
            NoirDialog(title = stringResource(R.string.component_gallery_dialog), onDismiss = { dialog = false }) {
                NoirSecondaryButton(
                    label = stringResource(R.string.component_gallery_close),
                    onClick = { dialog = false },
                )
            }
        }
    }
}

@Composable
private fun NoirComponentSurface(
    content: @Composable () -> Unit,
) {
    NoirScreenSurface(dormant = true, motion = false) {
        Column {
            NoirToolbar(
                title = stringResource(R.string.component_gallery_title),
                backLabel = stringResource(R.string.component_gallery_back),
                onBack = {},
            )
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(NoirSpacing.Content),
                verticalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
            ) {
                content()
            }
        }
    }
}
