package com.example.shortcutmaker

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import android.os.Build

class InstalledAppsRepository(context: Context) {
    private val packageManager = context.packageManager
    private val iconCache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun loadLaunchableApps(): List<AppEntry> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        return activities
            .asSequence()
            .filter { it.activityInfo?.enabled == true && it.activityInfo.applicationInfo.enabled }
            .distinctBy { it.activityInfo.packageName }
            .map { result ->
                val appInfo = result.activityInfo.applicationInfo
                AppEntry(
                    packageName = appInfo.packageName,
                    label = packageManager.getApplicationLabel(appInfo).toString(),
                    launchComponent = ComponentName(
                        result.activityInfo.packageName,
                        result.activityInfo.name
                    ),
                    isSystemApp =
                        (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun loadIcon(app: AppEntry): Bitmap {
        iconCache.get(app.packageName)?.let { return it }

        val drawable = packageManager.getApplicationIcon(app.packageName)
        val iconSize = 144
        val bitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888)
        val oldBounds = drawable.bounds
        try {
            drawable.setBounds(0, 0, iconSize, iconSize)
            drawable.draw(Canvas(bitmap))
        } finally {
            drawable.bounds = oldBounds
        }
        iconCache.put(app.packageName, bitmap)
        return bitmap
    }
}
