package com.elytra.sololauncher

import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.UserHandle

data class AppInfo(
    val label: String,
    val packageName: String,
    val user: UserHandle,
    val launcherActivityInfo: LauncherApps.ActivityInfo,
    var icon: Drawable? = null
)
