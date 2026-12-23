package com.elytra.sololauncher

import android.content.pm.LauncherActivityInfo
import android.graphics.drawable.Drawable
import android.os.UserHandle

data class AppInfo(
    val label: String,
    val packageName: String,
    val user: UserHandle,
    val launcherActivityInfo: LauncherActivityInfo,
    val isSystemApp: Boolean,
    var icon: Drawable? = null
)
