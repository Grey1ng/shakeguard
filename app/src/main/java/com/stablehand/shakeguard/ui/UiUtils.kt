package com.stablehand.shakeguard.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo

/** 本应用的无障碍服务是否已在系统设置里启用。 */
fun isServiceEnabled(context: Context): Boolean {
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
    return manager
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo?.serviceInfo?.packageName == context.packageName }
}

data class AppEntry(
    val label: String,
    val pkg: String,
    val system: Boolean,
)

/** 列出所有有桌面入口的应用，供「不干预清单」勾选。 */
fun loadLaunchableApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return runCatching { pm.queryIntentActivities(intent, 0) }
        .getOrDefault(emptyList())
        .asSequence()
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .filter { it.packageName != context.packageName }
        .map {
            AppEntry(
                label = it.loadLabel(pm).toString(),
                pkg = it.packageName,
                system = (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            )
        }
        .sortedBy { it.label.lowercase() }
        .toList()
}
