package com.developersbreach.bassnoir.feature.notifications

import kotlinx.coroutines.flow.StateFlow

/** Delivery capability, separate from the audio store's processing authority. */
interface NotificationsDelivery {
    val state: StateFlow<NotificationsDeliveryState>

    fun refresh()
}
