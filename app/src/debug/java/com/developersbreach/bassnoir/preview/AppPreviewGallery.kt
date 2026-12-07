package com.developersbreach.bassnoir.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.developersbreach.bassnoir.feature.home.AtlasHome
import com.developersbreach.bassnoir.feature.servicestatus.AtlasStatus
import com.developersbreach.bassnoir.feature.servicestatus.UnavailableStatusPreview
import com.developersbreach.bassnoir.feature.servicestatus.FailedCleanupStatusPreview
import com.developersbreach.bassnoir.feature.onboarding.OnboardingWelcomePreview
import com.developersbreach.bassnoir.feature.onboarding.OnboardingCompatibilityPreview
import com.developersbreach.bassnoir.feature.onboarding.OnboardingPermissionsPreview
import com.developersbreach.bassnoir.feature.onboarding.OnboardingReadyPreview
import com.developersbreach.bassnoir.feature.settings.SettingsDefaultPreview
import com.developersbreach.bassnoir.feature.settings.SettingsPreferencesOffPreview
import com.developersbreach.bassnoir.feature.settings.SettingsLimitedPreview
import com.developersbreach.bassnoir.feature.notifications.NotificationsSettingsPreview
import com.developersbreach.bassnoir.feature.quicksettings.QuickSettingsSetupPreview
import com.developersbreach.bassnoir.feature.compatibility.CompatibilityOverviewPreview
import com.developersbreach.bassnoir.feature.about.AboutScreenPreview
import com.developersbreach.bassnoir.feasibility.ui.BassBoostDormantPreview
import com.developersbreach.bassnoir.feasibility.ui.BassBoostGlobalPreview
import com.developersbreach.bassnoir.feasibility.ui.BassBoostExternalPreview
import com.developersbreach.bassnoir.feasibility.ui.BassBoostFixedDepthPreview
import com.developersbreach.bassnoir.feasibility.ui.BassBoostInterruptedPreview
import com.developersbreach.bassnoir.feasibility.ui.EqualizerActivePreview
import com.developersbreach.bassnoir.feasibility.ui.EqualizerBlockedPreview
import com.developersbreach.bassnoir.feasibility.ui.DynamicsProcessingActivePreview
import com.developersbreach.bassnoir.feasibility.ui.DynamicsProcessingNeutralPreview

/** Extra consolidated Studio previews. All state is static/simulated; no process graph or audio access. */
internal enum class PreviewGalleryCase(val stateId: String, val group: String) {
    HomeActive("home_active", "01 Home"),
    HomeOff("home_off", "01 Home"),
    HomeStarting("home_starting", "01 Home"),
    HomeWaiting("home_waiting", "01 Home"),
    HomeBlocked("home_blocked", "01 Home"),
    HomeInterrupted("home_interrupted", "01 Home"),
    HomeRouteBtSpeaker("home_route_bt_speaker", "01 Home"),
    HomeRouteUnknown("home_route_unknown", "01 Home"),
    HomeRouteMultiple("home_route_multiple", "01 Home"),
    Depth0("depth_0", "02 Depth"),
    Depth25("depth_25", "02 Depth"),
    Depth65("depth_65", "02 Depth"),
    Depth100("depth_100", "02 Depth"),
    DepthDormant("depth_dormant", "02 Depth"),
    DepthFixed("depth_fixed", "02 Depth"),
    RouteSpeaker("route_speaker", "03 Signal Path"),
    RouteHeadphones("route_headphones", "03 Signal Path"),
    RouteEarbuds("route_earbuds", "03 Signal Path"),
    RouteBtSpeaker("route_bt_speaker", "03 Signal Path"),
    RouteWired("route_wired", "03 Signal Path"),
    RouteUsb("route_usb", "03 Signal Path"),
    RouteBtGeneric("route_bt_generic", "03 Signal Path"),
    RouteLong("route_long", "03 Signal Path"),
    RouteUnknown("route_unknown", "03 Signal Path"),
    RouteMultiple("route_multiple", "03 Signal Path"),
    RouteOther("route_other", "03 Signal Path"),
    StatusActive("status_active", "04 Service Status"),
    StatusOff("status_off", "04 Service Status"),
    StatusStarting("status_starting", "04 Service Status"),
    StatusWaiting("status_waiting", "04 Service Status"),
    StatusBlocked("status_blocked", "04 Service Status"),
    StatusInterrupted("status_interrupted", "04 Service Status"),
    OnboardWelcome("onboard_welcome", "05 Onboarding"),
    OnboardCompatibility("onboard_compatibility", "05 Onboarding"),
    OnboardPermissions("onboard_permissions", "05 Onboarding"),
    OnboardReady("onboard_ready", "05 Onboarding"),
    SettingsDefault("settings_default", "06 Settings"),
    SettingsPreferencesOff("settings_preferences_off", "06 Settings"),
    SettingsLimited("settings_limited", "06 Settings"),
    SettingsNotifications("settings_notifications", "07 Notifications"),
    SettingsTile("settings_tile", "08 Quick Settings"),
    CompatOverview("compat_overview", "09 Compatibility"),
    About("about", "10 About"),
    StatusUnavailableUnknown("status_blocked", "04 Service Status / Unknown output"),
    StatusCleanupFailed("status_interrupted", "04 Service Status / Cleanup failure"),
    BassBoostDormant("home_off", "90 Laboratory / BassBoost"),
    BassBoostGlobal("home_active", "90 Laboratory / BassBoost"),
    BassBoostExternal("home_off", "90 Laboratory / External session"),
    BassBoostFixedDepth("depth_fixed", "90 Laboratory / BassBoost"),
    BassBoostInterrupted("home_interrupted", "90 Laboratory / BassBoost"),
    EqualizerActive("home_active", "90 Laboratory / Equalizer"),
    EqualizerBlocked("home_blocked", "90 Laboratory / Equalizer"),
    DynamicsProcessingActive("home_active", "90 Laboratory / DynamicsProcessing"),
    DynamicsProcessingNeutral("depth_0", "90 Laboratory / DynamicsProcessing"),
}

/** The render test and Studio wrappers deliberately use the same catalogue. */
@Composable
internal fun PreviewGalleryContent(case: PreviewGalleryCase) {
    key(case) {
        Box(Modifier.fillMaxSize().testTag("preview-gallery")) {
            when (case) {
                PreviewGalleryCase.HomeActive -> AtlasHome("home_active")
                PreviewGalleryCase.HomeOff -> AtlasHome("home_off")
                PreviewGalleryCase.HomeStarting -> AtlasHome("home_starting")
                PreviewGalleryCase.HomeWaiting -> AtlasHome("home_waiting")
                PreviewGalleryCase.HomeBlocked -> AtlasHome("home_blocked")
                PreviewGalleryCase.HomeInterrupted -> AtlasHome("home_interrupted")
                PreviewGalleryCase.HomeRouteBtSpeaker -> AtlasHome("home_route_bt_speaker")
                PreviewGalleryCase.HomeRouteUnknown -> AtlasHome("home_route_unknown")
                PreviewGalleryCase.HomeRouteMultiple -> AtlasHome("home_route_multiple")
                PreviewGalleryCase.Depth0 -> AtlasHome("depth_0")
                PreviewGalleryCase.Depth25 -> AtlasHome("depth_25")
                PreviewGalleryCase.Depth65 -> AtlasHome("depth_65")
                PreviewGalleryCase.Depth100 -> AtlasHome("depth_100")
                PreviewGalleryCase.DepthDormant -> AtlasHome("depth_dormant")
                PreviewGalleryCase.DepthFixed -> AtlasHome("depth_fixed")
                PreviewGalleryCase.RouteSpeaker -> AtlasHome("route_speaker")
                PreviewGalleryCase.RouteHeadphones -> AtlasHome("route_headphones")
                PreviewGalleryCase.RouteEarbuds -> AtlasHome("route_earbuds")
                PreviewGalleryCase.RouteBtSpeaker -> AtlasHome("route_bt_speaker")
                PreviewGalleryCase.RouteWired -> AtlasHome("route_wired")
                PreviewGalleryCase.RouteUsb -> AtlasHome("route_usb")
                PreviewGalleryCase.RouteBtGeneric -> AtlasHome("route_bt_generic")
                PreviewGalleryCase.RouteLong -> AtlasHome("route_long")
                PreviewGalleryCase.RouteUnknown -> AtlasHome("route_unknown")
                PreviewGalleryCase.RouteMultiple -> AtlasHome("route_multiple")
                PreviewGalleryCase.RouteOther -> AtlasHome("route_other")
                PreviewGalleryCase.StatusActive -> AtlasStatus("status_active")
                PreviewGalleryCase.StatusOff -> AtlasStatus("status_off")
                PreviewGalleryCase.StatusStarting -> AtlasStatus("status_starting")
                PreviewGalleryCase.StatusWaiting -> AtlasStatus("status_waiting")
                PreviewGalleryCase.StatusBlocked -> AtlasStatus("status_blocked")
                PreviewGalleryCase.StatusInterrupted -> AtlasStatus("status_interrupted")
                PreviewGalleryCase.OnboardWelcome -> OnboardingWelcomePreview()
                PreviewGalleryCase.OnboardCompatibility -> OnboardingCompatibilityPreview()
                PreviewGalleryCase.OnboardPermissions -> OnboardingPermissionsPreview()
                PreviewGalleryCase.OnboardReady -> OnboardingReadyPreview()
                PreviewGalleryCase.SettingsDefault -> SettingsDefaultPreview()
                PreviewGalleryCase.SettingsPreferencesOff -> SettingsPreferencesOffPreview()
                PreviewGalleryCase.SettingsLimited -> SettingsLimitedPreview()
                PreviewGalleryCase.SettingsNotifications -> NotificationsSettingsPreview()
                PreviewGalleryCase.SettingsTile -> QuickSettingsSetupPreview()
                PreviewGalleryCase.CompatOverview -> CompatibilityOverviewPreview()
                PreviewGalleryCase.About -> AboutScreenPreview()
                PreviewGalleryCase.StatusUnavailableUnknown -> UnavailableStatusPreview()
                PreviewGalleryCase.StatusCleanupFailed -> FailedCleanupStatusPreview()
                PreviewGalleryCase.BassBoostDormant -> BassBoostDormantPreview()
                PreviewGalleryCase.BassBoostGlobal -> BassBoostGlobalPreview()
                PreviewGalleryCase.BassBoostExternal -> BassBoostExternalPreview()
                PreviewGalleryCase.BassBoostFixedDepth -> BassBoostFixedDepthPreview()
                PreviewGalleryCase.BassBoostInterrupted -> BassBoostInterruptedPreview()
                PreviewGalleryCase.EqualizerActive -> EqualizerActivePreview()
                PreviewGalleryCase.EqualizerBlocked -> EqualizerBlockedPreview()
                PreviewGalleryCase.DynamicsProcessingActive -> DynamicsProcessingActivePreview()
                PreviewGalleryCase.DynamicsProcessingNeutral -> DynamicsProcessingNeutralPreview()
            }
        }
    }
}

@Preview(name = "home_active", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeActiveGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeActive)

@Preview(name = "home_off", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeOffGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeOff)

@Preview(name = "home_starting", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeStartingGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeStarting)

@Preview(name = "home_waiting", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeWaitingGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeWaiting)

@Preview(name = "home_blocked", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeBlockedGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeBlocked)

@Preview(name = "home_interrupted", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeInterruptedGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeInterrupted)

@Preview(name = "home_route_bt_speaker", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeRouteBtSpeakerGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeRouteBtSpeaker)

@Preview(name = "home_route_unknown", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeRouteUnknownGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeRouteUnknown)

@Preview(name = "home_route_multiple", group = "01 Home", widthDp = 390, heightDp = 844)
@Composable
private fun HomeRouteMultipleGallery() = PreviewGalleryContent(PreviewGalleryCase.HomeRouteMultiple)

@Preview(name = "depth_0", group = "02 Depth", widthDp = 390, heightDp = 300)
@Composable
private fun Depth0Gallery() = PreviewGalleryContent(PreviewGalleryCase.Depth0)

@Preview(name = "depth_25", group = "02 Depth", widthDp = 390, heightDp = 300)
@Composable
private fun Depth25Gallery() = PreviewGalleryContent(PreviewGalleryCase.Depth25)

@Preview(name = "depth_65", group = "02 Depth", widthDp = 390, heightDp = 300)
@Composable
private fun Depth65Gallery() = PreviewGalleryContent(PreviewGalleryCase.Depth65)

@Preview(name = "depth_100", group = "02 Depth", widthDp = 390, heightDp = 300)
@Composable
private fun Depth100Gallery() = PreviewGalleryContent(PreviewGalleryCase.Depth100)

@Preview(name = "depth_dormant", group = "02 Depth", widthDp = 390, heightDp = 300)
@Composable
private fun DepthDormantGallery() = PreviewGalleryContent(PreviewGalleryCase.DepthDormant)

@Preview(name = "depth_fixed", group = "02 Depth", widthDp = 390, heightDp = 300)
@Composable
private fun DepthFixedGallery() = PreviewGalleryContent(PreviewGalleryCase.DepthFixed)

@Preview(name = "route_speaker", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteSpeakerGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteSpeaker)

@Preview(name = "route_headphones", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteHeadphonesGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteHeadphones)

@Preview(name = "route_earbuds", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteEarbudsGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteEarbuds)

@Preview(name = "route_bt_speaker", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteBtSpeakerGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteBtSpeaker)

@Preview(name = "route_wired", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteWiredGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteWired)

@Preview(name = "route_usb", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteUsbGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteUsb)

@Preview(name = "route_bt_generic", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteBtGenericGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteBtGeneric)

@Preview(name = "route_long", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteLongGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteLong)

@Preview(name = "route_unknown", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteUnknownGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteUnknown)

@Preview(name = "route_multiple", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteMultipleGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteMultiple)

@Preview(name = "route_other", group = "03 Signal Path", widthDp = 390, heightDp = 160)
@Composable
private fun RouteOtherGallery() = PreviewGalleryContent(PreviewGalleryCase.RouteOther)

@Preview(name = "status_active", group = "04 Service Status", widthDp = 390, heightDp = 844)
@Composable
private fun StatusActiveGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusActive)

@Preview(name = "status_off", group = "04 Service Status", widthDp = 390, heightDp = 844)
@Composable
private fun StatusOffGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusOff)

@Preview(name = "status_starting", group = "04 Service Status", widthDp = 390, heightDp = 844)
@Composable
private fun StatusStartingGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusStarting)

@Preview(name = "status_waiting", group = "04 Service Status", widthDp = 390, heightDp = 844)
@Composable
private fun StatusWaitingGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusWaiting)

@Preview(name = "status_blocked", group = "04 Service Status", widthDp = 390, heightDp = 844)
@Composable
private fun StatusBlockedGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusBlocked)

@Preview(name = "status_interrupted", group = "04 Service Status", widthDp = 390, heightDp = 844)
@Composable
private fun StatusInterruptedGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusInterrupted)

@Preview(name = "onboard_welcome", group = "05 Onboarding", widthDp = 390, heightDp = 844)
@Composable
private fun OnboardWelcomeGallery() = PreviewGalleryContent(PreviewGalleryCase.OnboardWelcome)

@Preview(name = "onboard_compatibility", group = "05 Onboarding", widthDp = 390, heightDp = 844)
@Composable
private fun OnboardCompatibilityGallery() = PreviewGalleryContent(PreviewGalleryCase.OnboardCompatibility)

@Preview(name = "onboard_permissions", group = "05 Onboarding", widthDp = 390, heightDp = 844)
@Composable
private fun OnboardPermissionsGallery() = PreviewGalleryContent(PreviewGalleryCase.OnboardPermissions)

@Preview(name = "onboard_ready", group = "05 Onboarding", widthDp = 390, heightDp = 844)
@Composable
private fun OnboardReadyGallery() = PreviewGalleryContent(PreviewGalleryCase.OnboardReady)

@Preview(name = "settings_default", group = "06 Settings", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsDefaultGallery() = PreviewGalleryContent(PreviewGalleryCase.SettingsDefault)

@Preview(name = "settings_preferences_off", group = "06 Settings", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsPreferencesOffGallery() = PreviewGalleryContent(PreviewGalleryCase.SettingsPreferencesOff)

@Preview(name = "settings_limited", group = "06 Settings", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsLimitedGallery() = PreviewGalleryContent(PreviewGalleryCase.SettingsLimited)

@Preview(name = "settings_notifications", group = "07 Notifications", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsNotificationsGallery() = PreviewGalleryContent(PreviewGalleryCase.SettingsNotifications)

@Preview(name = "settings_tile", group = "08 Quick Settings", widthDp = 390, heightDp = 844)
@Composable
private fun SettingsTileGallery() = PreviewGalleryContent(PreviewGalleryCase.SettingsTile)

@Preview(name = "compat_overview", group = "09 Compatibility", widthDp = 390, heightDp = 844)
@Composable
private fun CompatOverviewGallery() = PreviewGalleryContent(PreviewGalleryCase.CompatOverview)

@Preview(name = "about", group = "10 About", widthDp = 390, heightDp = 844)
@Composable
private fun AboutGallery() = PreviewGalleryContent(PreviewGalleryCase.About)

@Preview(name = "status_interrupted", group = "04 Service Status / Cleanup failure", widthDp = 390, heightDp = 844)
@Composable
private fun StatusCleanupFailedGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusCleanupFailed)

@Preview(name = "home_off", group = "90 Laboratory / BassBoost", widthDp = 390, heightDp = 844)
@Composable
private fun BassBoostDormantGallery() = PreviewGalleryContent(PreviewGalleryCase.BassBoostDormant)

@Preview(name = "home_active", group = "90 Laboratory / BassBoost", widthDp = 390, heightDp = 844)
@Composable
private fun BassBoostGlobalGallery() = PreviewGalleryContent(PreviewGalleryCase.BassBoostGlobal)

@Preview(name = "home_off", group = "90 Laboratory / External session", widthDp = 390, heightDp = 844)
@Composable
private fun BassBoostExternalGallery() = PreviewGalleryContent(PreviewGalleryCase.BassBoostExternal)

@Preview(name = "depth_fixed", group = "90 Laboratory / BassBoost", widthDp = 390, heightDp = 844)
@Composable
private fun BassBoostFixedDepthGallery() = PreviewGalleryContent(PreviewGalleryCase.BassBoostFixedDepth)

@Preview(name = "home_interrupted", group = "90 Laboratory / BassBoost", widthDp = 390, heightDp = 844)
@Composable
private fun BassBoostInterruptedGallery() = PreviewGalleryContent(PreviewGalleryCase.BassBoostInterrupted)

@Preview(name = "home_active", group = "90 Laboratory / Equalizer", widthDp = 390, heightDp = 844)
@Composable
private fun EqualizerActiveGallery() = PreviewGalleryContent(PreviewGalleryCase.EqualizerActive)

@Preview(name = "home_blocked", group = "90 Laboratory / Equalizer", widthDp = 390, heightDp = 844)
@Composable
private fun EqualizerBlockedGallery() = PreviewGalleryContent(PreviewGalleryCase.EqualizerBlocked)

@Preview(name = "home_active", group = "90 Laboratory / DynamicsProcessing", widthDp = 390, heightDp = 844)
@Composable
private fun DynamicsProcessingActiveGallery() = PreviewGalleryContent(PreviewGalleryCase.DynamicsProcessingActive)

@Preview(name = "depth_0", group = "90 Laboratory / DynamicsProcessing", widthDp = 390, heightDp = 844)
@Composable
private fun DynamicsProcessingNeutralGallery() = PreviewGalleryContent(PreviewGalleryCase.DynamicsProcessingNeutral)

@Preview(name = "status_blocked", group = "04 Service Status / Unknown output", widthDp = 390, heightDp = 844)
@Composable
private fun StatusUnavailableUnknownGallery() = PreviewGalleryContent(PreviewGalleryCase.StatusUnavailableUnknown)
