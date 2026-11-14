package com.example.shortcutmaker

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import java.util.UUID

enum class PinRequestResult {
    REQUESTED,
    UNSUPPORTED,
    FAILED
}

fun requestPinnedShortcut(
    context: Context,
    app: AppEntry,
    label: String,
    iconBitmap: Bitmap
): PinRequestResult {
    val manager = context.getSystemService(ShortcutManager::class.java)
        ?: return PinRequestResult.UNSUPPORTED
    if (!manager.isRequestPinShortcutSupported) return PinRequestResult.UNSUPPORTED

    return try {
        val launchIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.launchComponent)
        val shortcut = ShortcutInfo.Builder(context, "${app.packageName}_${UUID.randomUUID()}")
            .setShortLabel(label)
            .setIntent(launchIntent)
            .setIcon(Icon.createWithBitmap(iconBitmap))
            .build()
        val callbackIntent = PendingIntent.getBroadcast(
            context,
            UUID.randomUUID().hashCode(),
            Intent(context, ShortcutPinnedReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (manager.requestPinShortcut(shortcut, callbackIntent.intentSender)) {
            PinRequestResult.REQUESTED
        } else {
            PinRequestResult.UNSUPPORTED
        }
    } catch (exception: IllegalArgumentException) {
        PinRequestResult.FAILED
    } catch (exception: SecurityException) {
        PinRequestResult.FAILED
    }
}
