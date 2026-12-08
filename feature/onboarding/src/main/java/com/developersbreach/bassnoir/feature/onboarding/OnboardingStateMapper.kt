package com.developersbreach.bassnoir.feature.onboarding

import com.developersbreach.bassnoir.core.datastore.PreferenceFailure
import com.developersbreach.bassnoir.core.ui.UiText

internal fun OnboardingState.afterCompletion(
    failure: PreferenceFailure?,
): OnboardingState {
    return copy(
        canRetry = failure?.canRetryStorage != false,
        saving = false,
        completed = failure == null,
        failure = failure?.let {
            UiText.Resource(
                id = if (it == PreferenceFailure.Corruption) {
                    R.string.onboarding_storage_corrupt
                } else {
                    R.string.onboarding_storage_error
                },
            )
        },
    )
}
