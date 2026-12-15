package com.developersbreach.bassnoir.production.system

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.developersbreach.bassnoir.feature.onboarding.OnboardingNotificationSnapshot

internal data class AndroidNotificationAccess(
    val granted: Boolean = false,
    val appEnabled: Boolean = false,
    val channelEnabled: Boolean = false,
    val failed: Boolean = false,
) {

    val enabled: Boolean get() = !failed && granted && appEnabled && channelEnabled
}

/** Shared read-only Android observation for onboarding, settings and native delivery. */
internal fun Context.readNotificationAccess(): AndroidNotificationAccess {
    return try {
        val manager = getSystemService(NotificationManager::class.java)
            ?: return AndroidNotificationAccess(failed = true)
        val channel = manager.getNotificationChannel(StatusNotificationPresentation.Channel)
        val groupBlocked = channel?.group?.let { manager.getNotificationChannelGroup(it)?.isBlocked } == true
        AndroidNotificationAccess(
            granted = Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
            appEnabled = manager.areNotificationsEnabled(),
            channelEnabled = channel?.importance != NotificationManager.IMPORTANCE_NONE && !groupBlocked,
        )
    } catch (_: SecurityException) {
        AndroidNotificationAccess(failed = true)
    } catch (_: IllegalArgumentException) {
        AndroidNotificationAccess(failed = true)
    }
}

internal fun Activity.notificationPermissionSnapshot(): OnboardingNotificationSnapshot {
    val access = readNotificationAccess()
    val runtime = Build.VERSION.SDK_INT >= 33
    return OnboardingNotificationSnapshot(
        permissionFlowAvailable = !access.failed,
        runtimePermissionRequired = runtime,
        granted = access.granted,
        appEnabled = access.appEnabled,
        channelEnabled = access.channelEnabled,
        shouldShowRationale = runtime && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS),
        revokedByPolicy = runtime && packageManager.isPermissionRevokedByPolicy(
            Manifest.permission.POST_NOTIFICATIONS,
            packageName,
        ),
    )
}
