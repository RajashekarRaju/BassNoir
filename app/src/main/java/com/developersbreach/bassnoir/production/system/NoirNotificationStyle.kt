package com.developersbreach.bassnoir.production.system

import android.app.Notification
import android.content.Context
import android.widget.RemoteViews
import com.developersbreach.bassnoir.R
import com.developersbreach.bassnoir.core.designsystem.NoirNotificationArtwork

/** Native decorations remain platform-owned; the entire app content has a reference-style backdrop. */
internal fun Notification.Builder.noirStyle(
    context: Context,
    title: CharSequence,
    body: CharSequence,
    interrupted: Boolean = false,
): Notification.Builder {
    fun content(
        layout: Int,
    ): RemoteViews {
        return RemoteViews(context.packageName, layout).apply {
            setInt(
                R.id.notification_surface,
                "setBackgroundResource",
                if (interrupted) {
                    R.drawable.noir_notification_surface_interrupted
                } else {
                    R.drawable.noir_notification_surface
                },
            )
            setImageViewBitmap(
                R.id.notification_ribbon,
                if (interrupted) NoirNotificationArtwork.interruptedBackground else NoirNotificationArtwork.background,
            )
            setTextViewText(R.id.notification_title, title)
            setTextViewText(R.id.notification_body, body)
            setTextColor(R.id.notification_title, NoirNotificationArtwork.text)
            setTextColor(R.id.notification_body, NoirNotificationArtwork.secondaryText)
        }
    }
    return setColor(if (interrupted) NoirNotificationArtwork.warning else NoirNotificationArtwork.accent)
        .setColorized(false)
        .setStyle(Notification.DecoratedCustomViewStyle())
        .setCustomContentView(content(layout = R.layout.notification_noir_compact))
        .setCustomBigContentView(content(layout = R.layout.notification_noir_expanded))
}
