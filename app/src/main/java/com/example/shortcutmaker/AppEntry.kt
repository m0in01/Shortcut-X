package com.example.shortcutmaker

import android.content.ComponentName

data class AppEntry(
    val packageName: String,
    val label: String,
    val launchComponent: ComponentName,
    val isSystemApp: Boolean
)
