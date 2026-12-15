package com.developersbreach.bassnoir.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.developersbreach.bassnoir.core.datastore.AppPreferenceRead
import com.developersbreach.bassnoir.core.datastore.AppPreferencesRepository
import com.developersbreach.bassnoir.core.datastore.PreferenceUpdate
import com.developersbreach.bassnoir.core.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class OnboardingViewModel(
    private val repository: AppPreferencesRepository,
    step: OnboardingStep,
) : ViewModel() {

    private val mutableState = MutableStateFlow(OnboardingState(step = step))
    val state = mutableState.asStateFlow()

    private val notificationMutex = Mutex()
    private var latestNotification = OnboardingNotificationSnapshot()

    fun onEvent(
        event: OnboardingEvent,
    ) {
        when (event) {
            is OnboardingEvent.NotificationObserved -> {
                refreshNotifications(snapshot = event.snapshot)
            }

            is OnboardingEvent.NotificationResult -> {
                mutableState.value = state.value.copy(notificationBusy = false)
                refreshNotifications(snapshot = event.snapshot)
            }

            is OnboardingEvent.NotificationAction -> {
                notificationAction(action = event.action)
            }

            OnboardingEvent.EffectHandled -> {
                mutableState.value = state.value.copy(notificationEffect = null)
            }

            OnboardingEvent.NotificationLaunchFailed -> {
                mutableState.value = state.value.copy(
                    notificationBusy = false,
                    failure = UiText.Resource(id = R.string.onboarding_notification_launch_failed),
                )
            }

            OnboardingEvent.Complete -> {
                if (state.value.step == OnboardingStep.Ready && state.value.canRetry &&
                    !state.value.saving &&
                    !state.value.completed
                ) {
                    mutableState.value = state.value.copy(saving = true)
                    viewModelScope.launch {
                        mutableState.value =
                            state.value.afterCompletion(repository.update(PreferenceUpdate.CompleteOnboarding))
                    }
                }
            }
        }
    }

    private fun refreshNotifications(
        snapshot: OnboardingNotificationSnapshot,
    ) {
        if (state.value.step != OnboardingStep.Permissions) return
        viewModelScope.launch {
            notificationMutex.withLock {
                latestNotification = snapshot
                val saved = repository.appPreferences.first()
                if (saved is AppPreferenceRead.Available) {
                    val history = saved.value
                    latestNotification = snapshot.copy(
                        requestedBefore = history.notificationRequested,
                        denialConfirmed = history.notificationDenialObserved,
                    )
                    // A rationale is positive evidence of a prior denial. A false callback is not.
                    if (snapshot.shouldShowRationale && !history.notificationDenialObserved) {
                        if (repository.update(PreferenceUpdate.NotificationRequestHistory(denialObserved = true)) !=
                            null
                        ) {
                            notificationStorageFailed()
                            return@withLock
                        }
                        latestNotification = latestNotification.copy(requestedBefore = true, denialConfirmed = true)
                    }
                    mutableState.value = state.value.copy(
                        notificationAccess = latestNotification.toNotificationAccess(),
                        failure = null,
                    )
                } else {
                    notificationStorageFailed()
                }
            }
        }
    }

    private fun notificationAction(
        action: OnboardingNotificationAction,
    ) {
        if (state.value.step != OnboardingStep.Permissions || state.value.notificationBusy) return
        when (action) {
            OnboardingNotificationAction.Continue -> {
                mutableState.value = state.value.copy(notificationEffect = OnboardingEffect.Continue)
            }

            OnboardingNotificationAction.Settings -> {
                if (state.value.notificationAccess.secondaryAction() == action) {
                    mutableState.value =
                        state.value.copy(notificationEffect = OnboardingEffect.OpenNotificationSettings)
                }
            }

            OnboardingNotificationAction.Request -> {
                mutableState.value = state.value.copy(notificationBusy = true)
                viewModelScope.launch {
                    notificationMutex.withLock {
                        val access = latestNotification.toNotificationAccess()
                        if (access.primaryAction() != action && access.secondaryAction() != action) {
                            mutableState.value = state.value.copy(notificationBusy = false)
                            return@withLock
                        }
                        val saved = repository.appPreferences.first() as? AppPreferenceRead.Available
                        if (saved == null || repository.update(
                                PreferenceUpdate.NotificationRequestHistory(
                                    denialObserved = saved.value.notificationDenialObserved ||
                                        latestNotification.shouldShowRationale,
                                ),
                            ) != null
                        ) {
                            notificationStorageFailed()
                            return@withLock
                        }
                        latestNotification = latestNotification.copy(requestedBefore = true)
                        mutableState.value = state.value.copy(
                            notificationEffect = OnboardingEffect.RequestNotifications,
                            failure = null,
                        )
                    }
                }
            }
        }
    }

    private fun notificationStorageFailed() {
        mutableState.value = state.value.copy(
            notificationBusy = false,
            notificationAccess = latestNotification.copy(requestedBefore = true).toNotificationAccess(),
            failure = UiText.Resource(id = R.string.onboarding_notification_storage_failed),
        )
    }
}
