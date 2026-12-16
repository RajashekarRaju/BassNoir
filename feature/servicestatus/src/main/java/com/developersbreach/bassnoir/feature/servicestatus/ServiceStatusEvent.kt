package com.developersbreach.bassnoir.feature.servicestatus

internal sealed interface ServiceStatusEvent {
    data object Back : ServiceStatusEvent

    data object DisableRequest : ServiceStatusEvent
}
