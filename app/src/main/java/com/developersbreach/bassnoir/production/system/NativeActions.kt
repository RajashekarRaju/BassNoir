package com.developersbreach.bassnoir.production.system

import android.app.Activity
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.feature.quicksettings.TileAddResult

internal fun Activity.addBassNoirTile(
    result: (TileAddResult) -> Unit,
) {
    if (Build.VERSION.SDK_INT < 33) {
        result(TileAddResult.Unavailable)
        return
    }
    val manager = getSystemService(StatusBarManager::class.java)
    if (manager == null) {
        result(TileAddResult.Unavailable)
        return
    }
    try {
        manager.requestAddTileService(
            ComponentName(this, BassNoirTileService::class.java),
            getString(R.string.app_name),
            Icon.createWithResource(this, R.drawable.noir_tile),
            mainExecutor,
        ) { code ->
            result(
                when (code) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> TileAddResult.Added
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> TileAddResult.AlreadyAdded
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> TileAddResult.NotAdded
                    else -> TileAddResult.Failed
                },
            )
        }
    } catch (
        _: SecurityException,
    ) {
        result(TileAddResult.Failed)
    } catch (_: IllegalArgumentException) {
        result(TileAddResult.Failed)
    }
}

internal fun Activity.openNotificationSettings(): Boolean {
    return try {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
