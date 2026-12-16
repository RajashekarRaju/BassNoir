package com.developersbreach.bassnoir.feature.onboarding.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.developersbreach.bassnoir.core.designsystem.NoirIcons
import com.developersbreach.bassnoir.core.designsystem.NoirInformationRow
import com.developersbreach.bassnoir.core.designsystem.NoirNotice
import com.developersbreach.bassnoir.core.designsystem.NoirPrimaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirScreenSurface
import com.developersbreach.bassnoir.core.designsystem.NoirSecondaryButton
import com.developersbreach.bassnoir.core.designsystem.NoirSpacing
import com.developersbreach.bassnoir.core.designsystem.NoirStepIndicator
import com.developersbreach.bassnoir.core.designsystem.NoirSupportRibbon
import com.developersbreach.bassnoir.core.designsystem.NoirText
import com.developersbreach.bassnoir.core.designsystem.NoirTextRole
import com.developersbreach.bassnoir.core.designsystem.NoirWordmark
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.onboarding.OnboardingNotificationAction
import com.developersbreach.bassnoir.feature.onboarding.OnboardingState
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.R
import com.developersbreach.bassnoir.feature.onboarding.description
import com.developersbreach.bassnoir.feature.onboarding.primaryAction
import com.developersbreach.bassnoir.feature.onboarding.primaryLabel
import com.developersbreach.bassnoir.feature.onboarding.secondaryAction
import com.developersbreach.bassnoir.feature.onboarding.secondaryLabel

@Composable
fun OnboardingScreen(
    state: OnboardingState,
    back: () -> Unit,
    next: () -> Unit,
    notificationAction: (OnboardingNotificationAction) -> Unit = {},
) {
    NoirScreenSurface(dormant = true, motion = false) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val availableHeight = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = availableHeight),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = NoirSpacing.Content, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NoirWordmark(
                                first = stringResource(R.string.onboarding_bass),
                                last = stringResource(R.string.onboarding_noir),
                                modifier = Modifier.weight(1f),
                            )
                            if (state.step != OnboardingStep.Welcome) {
                                NoirBackButton(label = stringResource(R.string.onboarding_back), onClick = back)
                            }
                        }
                        NoirSupportRibbon(
                            expanded = state.step != OnboardingStep.Permissions,
                            dormant = state.step == OnboardingStep.Permissions,
                            wide = true,
                            fitVertically = state.step != OnboardingStep.Permissions,
                        )
                        Column(
                            Modifier.fillMaxWidth().padding(NoirSpacing.Content),
                            verticalArrangement = Arrangement.spacedBy(NoirSpacing.Section),
                        ) {
                            OnboardingProgress(step = state.step)
                            NoirText(
                                text = stringResource(
                                    when (state.step) {
                                        OnboardingStep.Welcome -> R.string.onboarding_step_welcome
                                        OnboardingStep.Compatibility -> R.string.onboarding_step_compatibility
                                        OnboardingStep.Permissions -> R.string.onboarding_step_permissions
                                        OnboardingStep.Ready -> R.string.onboarding_step_ready
                                    },
                                ),
                                role = NoirTextRole.Detail,
                                color = NoirColors.Violet,
                            )
                            val title = when (state.step) {
                                OnboardingStep.Welcome -> R.string.onboarding_welcome_title
                                OnboardingStep.Compatibility -> R.string.onboarding_compatibility_title
                                OnboardingStep.Permissions -> R.string.onboarding_permissions_title
                                OnboardingStep.Ready -> R.string.onboarding_ready_title
                            }
                            val body = when (state.step) {
                                OnboardingStep.Welcome -> R.string.onboarding_welcome_body
                                OnboardingStep.Compatibility -> R.string.onboarding_compatibility_body
                                OnboardingStep.Permissions -> R.string.onboarding_permissions_body
                                OnboardingStep.Ready -> R.string.onboarding_ready_body
                            }
                            NoirText(
                                text = stringResource(title),
                                role = NoirTextRole.Headline,
                                modifier = Modifier.semantics { heading() },
                            )
                            NoirText(text = stringResource(body), role = NoirTextRole.Lead)
                            when (state.step) {
                                OnboardingStep.Compatibility -> {
                                    NoirInformationRow(
                                        icon = NoirIcons.Wave,
                                        title = stringResource(R.string.onboarding_supported),
                                        description = stringResource(R.string.onboarding_supported_body),
                                    )
                                    NoirInformationRow(
                                        icon = NoirIcons.Headphones,
                                        title = stringResource(R.string.onboarding_output),
                                        description = stringResource(R.string.onboarding_output_body),
                                    )
                                    NoirInformationRow(
                                        icon = NoirIcons.Shield,
                                        title = stringResource(R.string.onboarding_transparent),
                                        description = stringResource(R.string.onboarding_transparent_body),
                                    )
                                }

                                OnboardingStep.Permissions -> {
                                    NoirInformationRow(
                                        icon = NoirIcons.Shield,
                                        title = stringResource(R.string.onboarding_access),
                                        description = stringResource(R.string.onboarding_access_body),
                                    )
                                    NoirInformationRow(
                                        icon = NoirIcons.Bell,
                                        title = stringResource(R.string.onboarding_notifications),
                                        description = stringResource(state.notificationAccess.description()),
                                    )
                                }

                                else -> { }
                            }
                            state.failure?.let {
                                NoirNotice(message = it.resolve(), warning = true)
                            }
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(NoirSpacing.Content),
                        verticalArrangement = Arrangement.spacedBy(NoirSpacing.ControlPadding),
                    ) {
                        if (state.canRetry || state.saving) {
                            NoirPrimaryButton(
                                label = stringResource(
                                    if (state.step == OnboardingStep.Ready) {
                                        R.string.onboarding_complete
                                    } else if (state.step == OnboardingStep.Permissions) {
                                        state.notificationAccess.primaryLabel()
                                    } else {
                                        R.string.onboarding_continue
                                    },
                                ),
                                onClick = {
                                    if (state.step == OnboardingStep.Permissions) {
                                        notificationAction(state.notificationAccess.primaryAction())
                                    } else {
                                        next()
                                    }
                                },
                                loading = state.saving,
                                enabled = !state.notificationBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.step == OnboardingStep.Permissions) {
                            state.notificationAccess.secondaryLabel()?.let { label ->
                                NoirSecondaryButton(
                                    label = stringResource(label),
                                    enabled = !state.notificationBusy,
                                    onClick = {
                                        notificationAction(state.notificationAccess.secondaryAction())
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingProgress(
    step: OnboardingStep,
) {
    val selected = when (step) {
        OnboardingStep.Welcome -> 0
        OnboardingStep.Compatibility -> 1
        OnboardingStep.Permissions, OnboardingStep.Ready -> 2
    }
    NoirStepIndicator(
        step = selected,
        count = 3,
        completed = step == OnboardingStep.Ready,
        description = stringResource(
            if (step == OnboardingStep.Ready) {
                R.string.onboarding_progress_complete
            } else {
                R.string.onboarding_progress_step
            },
            selected + 1,
            3,
        ),
        modifier = Modifier.width(84.dp),
    )
}
