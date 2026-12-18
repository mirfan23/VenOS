package com.vendsar.venos.launcher

import android.app.Notification
import android.os.Process
import android.os.UserHandle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal data class AppBadgeKey(val packageName: String, val user: UserHandle)

internal val LocalNotificationBadges = compositionLocalOf<Map<AppBadgeKey, Int>> { emptyMap() }

internal fun badgeCounts(
    notifications: Array<out StatusBarNotification>,
    rankings: NotificationListenerService.RankingMap,
): Map<AppBadgeKey, Int> {
    val ranking = NotificationListenerService.Ranking()
    val eligible = notifications.filter { rankings.getRanking(it.key, ranking) && ranking.canShowBadge() }
    fun StatusBarNotification.isSummary() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
    val childGroups = eligible.filterNot { it.isSummary() }.mapTo(hashSetOf()) { it.groupKey }
    return buildMap {
        for (entry in eligible) {
            if (entry.isSummary() && entry.groupKey in childGroups) continue
            val key = AppBadgeKey(entry.packageName, entry.user)
            put(key, (getOrDefault(key, 0) + entry.notification.number.coerceIn(1, 100)).coerceAtMost(100))
        }
    }
}

@Composable
internal fun AppNotificationBadge(app: LauncherApp, modifier: Modifier = Modifier) {
    val count = LocalNotificationBadges.current[
        AppBadgeKey(app.component.packageName, app.user ?: Process.myUserHandle())
    ] ?: return
    Text(
        if (count > 99) "99+" else count.toString(),
        modifier.background(Color(0xFFB52546), CircleShape).padding(horizontal = 4.dp, vertical = 1.dp)
            .semantics { contentDescription = if (count > 99) "Lebih dari 99 notifikasi" else "$count notifikasi" },
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
    )
}
