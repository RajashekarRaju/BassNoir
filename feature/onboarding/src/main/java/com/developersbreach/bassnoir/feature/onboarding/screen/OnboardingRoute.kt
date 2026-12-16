package com.developersbreach.bassnoir.feature.onboarding.screen

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.developersbreach.bassnoir.feature.onboarding.OnboardingEffect
import com.developersbreach.bassnoir.feature.onboarding.OnboardingEvent
import com.developersbreach.bassnoir.feature.onboarding.OnboardingNotificationSnapshot
import com.developersbreach.bassnoir.feature.onboarding.OnboardingStep
import com.developersbreach.bassnoir.feature.onboarding.OnboardingViewModel

@Composable
fun OnboardingRoute(
    viewModel: OnboardingViewModel,
    back: () -> Unit,
    notificationSnapshot: () -> OnboardingNotificationSnapshot,
    openNotificationSettings: () -> Boolean,
    next: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Registered unconditionally so ActivityResultRegistry can restore an in-flight system dialog.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onEvent(OnboardingEvent.NotificationResult(snapshot = notificationSnapshot()))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onEvent(OnboardingEvent.NotificationObserved(snapshot = notificationSnapshot()))
    }
    LaunchedEffect(state.notificationEffect) {
        val effect = state.notificationEffect ?: return@LaunchedEffect
        // Acknowledge before launch. Recreation cannot replay a consumed request or settings intent.
        viewModel.onEvent(OnboardingEvent.EffectHandled)
        when (effect) {
            OnboardingEffect.Continue -> {
                next()
            }

            OnboardingEffect.OpenNotificationSettings -> {
                if (!openNotificationSettings()) viewModel.onEvent(OnboardingEvent.NotificationLaunchFailed)
            }

            OnboardingEffect.RequestNotifications -> {
                if (Build.VERSION.SDK_INT >= 33) {
                    try {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } catch (_: IllegalStateException) {
                        viewModel.onEvent(OnboardingEvent.NotificationLaunchFailed)
                    } catch (_: ActivityNotFoundException) {
                        viewModel.onEvent(OnboardingEvent.NotificationLaunchFailed)
                    } catch (_: SecurityException) {
                        viewModel.onEvent(OnboardingEvent.NotificationLaunchFailed)
                    }
                } else {
                    viewModel.onEvent(OnboardingEvent.NotificationResult(snapshot = notificationSnapshot()))
                }
            }
        }
    }
    OnboardingScreen(
        state = state,
        back = back,
        notificationAction = { action ->
            viewModel.onEvent(OnboardingEvent.NotificationObserved(snapshot = notificationSnapshot()))
            viewModel.onEvent(OnboardingEvent.NotificationAction(action = action))
        },
        next = {
            if (state.step == OnboardingStep.Ready) {
                viewModel.onEvent(OnboardingEvent.Complete)
            } else {
                next()
            }
        },
    )
}
