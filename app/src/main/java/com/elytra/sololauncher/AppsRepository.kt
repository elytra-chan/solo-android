package com.elytra.sololauncher

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.widget.Toast
import java.text.Collator
import java.util.Locale

class AppsRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val collator = Collator.getInstance(Locale.getDefault()).apply {
        strength = Collator.PRIMARY
    }

    fun loadInstalledApps(): List<AppInfo> {
        val list = mutableListOf<AppInfo>()
        val profiles = userManager.userProfiles

        for (profile in profiles) {
            val activities = launcherApps.getActivityList(null, profile)
            for (info in activities) {
                // Excluirnos a nosotros mismos del listado del launcher
                if (info.applicationInfo.packageName == context.packageName) continue

                val label = info.label?.toString() ?: info.name
                list.add(
                    AppInfo(
                        label = label,
                        packageName = info.applicationInfo.packageName,
                        user = profile,
                        launcherActivityInfo = info,
                        icon = info.getIcon(0)
                    )
                )
            }
        }

        return list.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    fun filterApps(apps: List<AppInfo>, query: String): List<AppInfo> {
        if (query.isBlank()) return apps
        val normalizedQuery = normalize(query)

        val exactMatches = mutableListOf<AppInfo>()
        val startsWithMatches = mutableListOf<AppInfo>()
        val wordStartsWithMatches = mutableListOf<AppInfo>()
        val containsMatches = mutableListOf<AppInfo>()

        for (app in apps) {
            val normalizedLabel = normalize(app.label)
            val words = normalizedLabel.split("\\s+".toRegex())

            when {
                normalizedLabel == normalizedQuery -> exactMatches.add(app)
                normalizedLabel.startsWith(normalizedQuery) -> startsWithMatches.add(app)
                words.any { it.startsWith(normalizedQuery) } -> wordStartsWithMatches.add(app)
                normalizedLabel.contains(normalizedQuery) -> containsMatches.add(app)
            }
        }

        return exactMatches + startsWithMatches + wordStartsWithMatches + containsMatches
    }

    private fun normalize(input: String): String {
        val normalized = java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD)
        return "\\p{InCombiningDiacriticalMarks}+".toRegex().replace(normalized, "").lowercase(Locale.getDefault())
    }

    fun launchApp(app: AppInfo) {
        try {
            launcherApps.startMainActivity(
                app.launcherActivityInfo.componentName,
                app.user,
                app.launcherActivityInfo.getBadgedBounds(app.user),
                null
            )
        } catch (e: Exception) {
            Toast.makeText(context, "No se pudo iniciar la aplicación", Toast.LENGTH_SHORT).show()
        }
    }

    fun openAppInfo(app: AppInfo) {
        try {
            launcherApps.startAppDetailsActivity(
                app.launcherActivityInfo.componentName,
                app.user,
                null,
                null
            )
        } catch (e: Exception) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun uninstallApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun getShortcuts(app: AppInfo): List<android.content.pm.ShortcutInfo> {
        return try {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackageName(app.packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            launcherApps.getShortcuts(query, app.user) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun launchShortcut(app: AppInfo, shortcut: android.content.pm.ShortcutInfo) {
        try {
            launcherApps.startShortcut(
                app.packageName,
                shortcut.id,
                null,
                null,
                app.user
            )
        } catch (e: Exception) {
            Toast.makeText(context, "No se pudo abrir el acceso directo", Toast.LENGTH_SHORT).show()
        }
    }
}
