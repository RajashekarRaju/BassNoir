package com.developersbreach.bassnoir.core.navigation

/** Route identity grants no platform or audio authority. */
enum class NoirRoute {
    Welcome,
    OnboardingCompatibility,
    Permissions,
    Ready,
    Home,
    Settings,
    Notifications,
    QuickSettings,
    Compatibility,
    ServiceStatus,
    About,
    ;

    val onboarding: Boolean get() = this in setOf(Welcome, OnboardingCompatibility, Permissions, Ready)
    val parent: NoirRoute? get() =
        when (this) {
            Welcome, Home -> null
            OnboardingCompatibility -> Welcome
            Permissions -> OnboardingCompatibility
            Ready -> Permissions
            Settings, ServiceStatus, About -> Home
            Notifications, QuickSettings, Compatibility -> Settings
        }
}
