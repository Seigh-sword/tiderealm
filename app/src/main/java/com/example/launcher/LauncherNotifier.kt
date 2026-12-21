package com.example.launcher

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Real Android OS notification dispatcher for Tiderelealms Launcher.
 * Posts expandable BigTextStyle notifications with full release changelogs
 * and direct PendingIntent actions that open the Changelog modal in-app.
 */
class LauncherNotifier(private val context: Context) {
    companion object {
        const val CHANNEL_UPDATES = "tiderelealms_updates_v2"
        const val EXTRA_OPEN_CHANGELOG_TAG = "extra_open_changelog_tag"
        const val EXTRA_OPEN_PROFILE_ID = "extra_open_profile_id"
        const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"
        const val ID_TEST = 9001
    }

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_UPDATES,
                "Tiderelealms Updates & Changelogs",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new Tiderelealms release is available, including changelog notes."
                enableVibration(true)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    fun hasPostPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun postUpdateAvailable(profileId: String, profileName: String, release: GitHubRelease) {
        if (!hasPostPermission()) return
        val changelogClean = formatPlainChangelog(release.body)
        val summary = "Tap to view full changelog & update $profileName"
        val bigText = buildString {
            append(release.name.ifBlank { release.tagName })
            if (release.sourceRepo.isNotBlank()) append(" (${release.sourceRepo})")
            append("\n")
            if (changelogClean.isNotBlank()) {
                append(changelogClean.take(420))
                if (changelogClean.length > 420) append("…")
            } else {
                append("A newer version is ready to download and install.")
            }
        }

        val openChangelogIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHANGELOG_TAG, release.tagName)
            putExtra(EXTRA_OPEN_PROFILE_ID, profileId)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentPi = PendingIntent.getActivity(
            context,
            ("upd_${profileId}_${release.tagName}").hashCode(),
            openChangelogIntent,
            piFlags
        )

        val openLauncherIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        }
        val openPi = PendingIntent.getActivity(
            context,
            ("open_${profileId}_${release.tagName}").hashCode(),
            openLauncherIntent,
            piFlags
        )

        runCatching {
            val notif = NotificationCompat.Builder(context, CHANNEL_UPDATES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Tiderelealms ${release.tagName} Available")
                .setContentText(summary)
                .setSubText(profileName)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(bigText)
                        .setBigContentTitle("Update Ready: ${release.tagName}")
                        .setSummaryText(release.sourceRepo.ifBlank { "GitHub Releases" })
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
                .addAction(0, "VIEW CHANGELOG", contentPi)
                .addAction(0, "OPEN LAUNCHER", openPi)
                .build()
            NotificationManagerCompat.from(context).notify(
                ("update_${profileId}").hashCode(),
                notif
            )
        }
    }

    fun postSimple(title: String, body: String, notificationId: Int, changelogTag: String? = null, profileId: String? = null) {
        if (!hasPostPermission()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (changelogTag != null) putExtra(EXTRA_OPEN_CHANGELOG_TAG, changelogTag)
            if (profileId != null) putExtra(EXTRA_OPEN_PROFILE_ID, profileId)
            putExtra(EXTRA_OPEN_NOTIFICATIONS, changelogTag == null)
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val notif = NotificationCompat.Builder(context, CHANNEL_UPDATES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pi)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notif)
        }
    }

    fun postTestNotification(latestRelease: GitHubRelease?, currentVersionTag: String) {
        if (latestRelease != null) {
            postUpdateAvailable(LauncherConfig.BUILT_IN_PROFILE_ID, "Tiderealms (Official)", latestRelease)
        } else {
            val sample = GitHubRelease(
                tagName = currentVersionTag,
                name = "Tiderelealms Notification Test",
                body = "- Real Android shade notifications are active\n- Expand alerts to read full changelogs\n- Tap any alert to open its changelog inside the launcher",
                publishedAt = "",
                prerelease = false,
                htmlUrl = "",
                sourceRepo = LauncherConfig.DEFAULT_GITHUB_REPO
            )
            postUpdateAvailable(LauncherConfig.BUILT_IN_PROFILE_ID, "Test Alert", sample)
        }
    }

    fun formatPlainChangelog(markdown: String): String {
        if (markdown.isBlank()) return ""
        return markdown
            .lines()
            .map { line ->
                line.trim()
                    .removePrefix("### ").removePrefix("## ").removePrefix("# ")
                    .replace("**", "")
                    .replace("`", "")
                    .let { if (it.startsWith("- ") || it.startsWith("* ")) "• " + it.drop(2) else it }
            }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }
}
