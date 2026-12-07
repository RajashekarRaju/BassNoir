package com.developersbreach.bassnoir.feature.onboarding.screen

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.developersbreach.bassnoir.core.designsystem.*
import com.developersbreach.bassnoir.core.ui.resolve
import com.developersbreach.bassnoir.feature.onboarding.OnboardingState
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.R

@Composable
fun OnboardingScreen(state: OnboardingState, back: () -> Unit, next: () -> Unit) {
    NoirScreenSurface(dormant = true, motion = false) {
      BoxWithConstraints(Modifier.fillMaxSize()) {
        val availableHeight = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
          Column(Modifier.fillMaxWidth().heightIn(min = availableHeight), verticalArrangement = Arrangement.SpaceBetween) {
           Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = NoirSpacing.Content, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                NoirWordmark(stringResource(R.string.onboarding_bass), stringResource(R.string.onboarding_noir), Modifier.weight(1f))
                if (state.step != OnboardingStep.Welcome) NoirBackButton(stringResource(R.string.onboarding_back), back)
            }
            NoirSupportRibbon(expanded = state.step == OnboardingStep.Welcome || state.step == OnboardingStep.Ready, dormant = state.step == OnboardingStep.Permissions)
            Column(Modifier.fillMaxWidth().padding(NoirSpacing.Content), verticalArrangement = Arrangement.spacedBy(NoirSpacing.Section)) {
        OnboardingProgress(state.step)
        NoirText(stringResource(when (state.step) {
            OnboardingStep.Welcome -> R.string.onboarding_step_welcome
            OnboardingStep.Compatibility -> R.string.onboarding_step_compatibility
            OnboardingStep.Permissions -> R.string.onboarding_step_permissions
            OnboardingStep.Ready -> R.string.onboarding_step_ready
        }), NoirTextRole.Detail, color = NoirColors.Violet)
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
        NoirText(stringResource(title), NoirTextRole.Headline)
        NoirText(stringResource(body), NoirTextRole.Lead)
        when (state.step) {
            OnboardingStep.Compatibility -> {
                NoirInformationRow(NoirIcons.Wave, stringResource(R.string.onboarding_supported), stringResource(R.string.onboarding_supported_body))
                NoirInformationRow(NoirIcons.Headphones, stringResource(R.string.onboarding_output), stringResource(R.string.onboarding_output_body))
                NoirInformationRow(NoirIcons.Shield, stringResource(R.string.onboarding_transparent), stringResource(R.string.onboarding_transparent_body))
            }
            OnboardingStep.Permissions -> {
                NoirInformationRow(NoirIcons.Shield, stringResource(R.string.onboarding_access), stringResource(R.string.onboarding_access_body))
                NoirInformationRow(NoirIcons.Bell, stringResource(R.string.onboarding_notifications), stringResource(R.string.onboarding_notifications_body))
            }
            else -> Unit
        }
        state.failure?.let { NoirNotice(it.resolve(), warning = true) }
            }
           }
           Column(Modifier.fillMaxWidth().padding(NoirSpacing.Content)) {
        if (state.saving) NoirNotice(stringResource(R.string.onboarding_saving), warning = false)
        else if (state.canRetry) NoirPrimaryButton(stringResource(if (state.step == OnboardingStep.Ready) R.string.onboarding_complete else R.string.onboarding_continue), next, Modifier.fillMaxWidth())
               }
          }
        }
      }
    }
}

@Composable
private fun OnboardingProgress(step: OnboardingStep) {
    val selected = when (step) {
        OnboardingStep.Welcome -> 0
        OnboardingStep.Compatibility -> 1
        OnboardingStep.Permissions, OnboardingStep.Ready -> 2
    }
    androidx.compose.foundation.Canvas(Modifier.width(84.dp).height(3.dp)) {
        var x = 0f
        repeat(3) { index ->
            val width = (if (index == selected) 32.dp else 20.dp).toPx()
            drawRoundRect(if (index == selected) NoirColors.Violet else NoirColors.Line,
                topLeft = androidx.compose.ui.geometry.Offset(x, 0f),
                size = androidx.compose.ui.geometry.Size(width, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height))
            x += width + 6.dp.toPx()
        }
    }
}
