package com.vendsar.venos.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import java.text.Collator

internal fun Context.loadLauncherApps(): List<LauncherApp> {
    val launcher = getSystemService(LauncherApps::class.java)
    val users = getSystemService(UserManager::class.java)
    val current = Process.myUserHandle()
    val profiles = runCatching { launcher.profiles }.getOrDefault(emptyList())
    val list = (listOf(current) + profiles).distinct().flatMap { user ->
        val serial = if (user == current) null else runCatching {
            users.getSerialNumberForUser(user).takeIf { it >= 0 }
        }.getOrNull()
        if (user != current && serial == null) return@flatMap emptyList()
        runCatching { launcher.getActivityList(null, user) }.getOrDefault(emptyList())
            .filter { it.componentName.packageName != packageName }
            .map { activity ->
                LauncherApp(
                    activity.label.toString(), activity.componentName, activity.applicationInfo.sourceDir,
                    activity.applicationInfo.category, user, serial,
                )
            }
    }
    val currentFallback = if (list.none { it.user == current }) {
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }
            .map {
                LauncherApp(
                    it.loadLabel(packageManager).toString(),
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                    it.activityInfo.applicationInfo.sourceDir,
                    it.activityInfo.applicationInfo.category,
                )
            }
    } else emptyList()
    val collator = Collator.getInstance()
    return (list + currentFallback).distinctBy(LauncherApp::key)
        .sortedWith(compareBy(collator) { it.displayName })
}
