package com.developersbreach.bassnoir.core.navigation

/** Only registered destinations belong here. Route identity grants no platform or audio authority. */
enum class NoirRoute {
    Home,
    ServiceStatus;

    val parent: NoirRoute?
        get() = when (this) {
            Home -> null
            ServiceStatus -> Home
        }
}
