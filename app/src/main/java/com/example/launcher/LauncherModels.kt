package com.example.launcher

import java.util.Locale

data class LauncherConfig(
    val defaultRepo: String = DEFAULT_GITHUB_REPO,
    val autoCheckOnStart: Boolean = true,
    val offlineMode: Boolean = false,
    val osNotificationsEnabled: Boolean = true,
    val showLoadingTips: Boolean = true,
    val compactProfiles: Boolean = false,
    val selectedProfileId: String = BUILT_IN_PROFILE_ID,
    val lastCheckedAt: Long = 0L,
    val lastNotifiedTag: String = "",
    val lastStatus: String = "Ready — tracking $DEFAULT_GITHUB_REPO"
) {
    companion object {
        const val BUILT_IN_PROFILE_ID = "profile_builtin"
        const val DEFAULT_GITHUB_REPO = "Seigh-sword/tiderealm"
        const val AUTO_LATEST_TAG = "AUTO_LATEST"
    }
}

data class GitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val publishedAt: String,
    val prerelease: Boolean,
    val htmlUrl: String,
    val sourceRepo: String = LauncherConfig.DEFAULT_GITHUB_REPO,
    val apkName: String = "",
    val apkDownloadUrl: String = "",
    val apkSizeBytes: Long = 0L,
    val expectedSha256: String = "",
    val localSha256: String = "",
    val localApkPath: String = ""
) {
    val hasApk: Boolean get() = apkDownloadUrl.isNotBlank()
    val isDownloaded: Boolean get() = localApkPath.isNotBlank()
}

data class LaunchProfile(
    val id: String,
    val name: String,
    val repo: String = LauncherConfig.DEFAULT_GITHUB_REPO,
    val versionTag: String = LauncherConfig.AUTO_LATEST_TAG,
    val resolvedVersionTag: String = "",
    val worldId: String = "",
    val isBuiltIn: Boolean = false,
    val trustedRepo: Boolean = false,
    val includePrereleases: Boolean = false,
    val pinned: Boolean = false,
    val accentColor: Long = 0xFFFFD94D,
    val notes: String = "",
    val fpsOverride: Int = 0, // 0 = follow global Config, else 30/60/90/120
    val lowBatteryMode: Boolean = false,
    val launchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastLaunchedAt: Long = 0L,
    val lastCheckedAt: Long = 0L
) {
    val isDefaultRepo: Boolean
        get() = repo.equals(LauncherConfig.DEFAULT_GITHUB_REPO, ignoreCase = true)
    val isAutoLatest: Boolean
        get() = versionTag == LauncherConfig.AUTO_LATEST_TAG
}

data class LauncherNotification(
    val id: String,
    val title: String,
    val body: String,
    val kind: String = "info", // info, update, success, warn, error
    val timestamp: Long = System.currentTimeMillis(),
    val read: Boolean = false
)

data class DownloadProgress(
    val profileId: String,
    val tagName: String,
    val downloadedBytes: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class RepoTrustPrompt(
    val repo: String,
    val profileName: String,
    val actionLabel: String,
    val pendingProfileId: String? = null,
    val pendingCreateParams: PendingProfileCreate? = null
)

data class PendingProfileCreate(
    val name: String,
    val repo: String,
    val versionTag: String,
    val worldId: String,
    val createNewWorld: Boolean,
    val includePrereleases: Boolean,
    val accentColor: Long,
    val notes: String,
    val fpsOverride: Int,
    val lowBatteryMode: Boolean
)

data class LauncherUiState(
    val currentVersionTag: String = "",
    val config: LauncherConfig = LauncherConfig(),
    val profiles: List<LaunchProfile> = emptyList(),
    val releasesByProfile: Map<String, List<GitHubRelease>> = emptyMap(),
    val notifications: List<LauncherNotification> = emptyList(),
    val binaryStats: BinaryStats = BinaryStats(),
    val isCheckingProfileId: String? = null,
    val activeDownload: DownloadProgress? = null,
    val latestUpdate: GitHubRelease? = null,
    val bannerMessage: String = "",
    val bannerIsGood: Boolean = true,
    val needsInstallPermission: Boolean = false,
    val pendingInstallTag: String? = null,
    val pendingInstallProfileId: String? = null,
    val trustPrompt: RepoTrustPrompt? = null,
    val showNotificationsSheet: Boolean = false,
    val activeChangelog: GitHubRelease? = null,
    val activeChangelogProfileId: String? = null,
    val isLaunching: Boolean = false,
    val launchProgress: Float = 0f,
    val launchTip: String = ""
) {
    val unreadCount: Int get() = notifications.count { !it.read }
    val selectedProfile: LaunchProfile?
        get() = profiles.firstOrNull { it.id == config.selectedProfileId } ?: profiles.firstOrNull()
    val isChecking: Boolean get() = isCheckingProfileId != null
}

object LauncherVersion {
    private val REPO_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val GITHUB_HOST_REGEX = Regex("^https://(?:www\\.)?github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)(?:[/?#].*)?$", RegexOption.IGNORE_CASE)
    private val ALLOWED_ASSET_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "codeload.github.com"
    )

    val PROFILE_ACCENTS: List<Long> = listOf(
        0xFFFFD94D, // Gold
        0xFF67E8F9, // Cyan
        0xFF7DFF9A, // Emerald
        0xFFC9A8FF, // Violet
        0xFFF87171, // Coral
        0xFFFB923C, // Amber
        0xFF60A5FA, // Sky
        0xFFF472B6  // Rose
    )

    val LAUNCH_TIPS: List<String> = listOf(
        "TIP: 123 procedural biomes wait beyond the harbor.",
        "TIP: Launcher data uses compressed TDRB binary maps.",
        "TIP: Pin favorite profiles to keep them at the top.",
        "TIP: Custom repos require your trust before fetching.",
        "TIP: Auto-Latest keeps the default profile up to date.",
        "TIP: Offline NPC voices stay disabled until enabled in Config.",
        "TIP: Export .TDRB backups in Config to save all profiles.",
        "TIP: Bluetooth co-op supports PvP duels & boss sharing."
    )

    fun normalizeTag(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "v1.0"
        return if (trimmed.startsWith("v", ignoreCase = true)) trimmed else "v$trimmed"
    }

    fun normalizeRepo(input: String): String? {
        val raw = input.trim().removeSuffix("/")
        if (raw.isEmpty()) return null
        val candidate = when {
            raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true) -> {
                val https = raw.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
                val m = GITHUB_HOST_REGEX.matchEntire(https) ?: return null
                "${m.groupValues[1]}/${m.groupValues[2].removeSuffix(".git")}"
            }
            raw.startsWith("github.com/", ignoreCase = true) -> {
                val m = GITHUB_HOST_REGEX.matchEntire("https://$raw") ?: return null
                "${m.groupValues[1]}/${m.groupValues[2].removeSuffix(".git")}"
            }
            else -> raw.removeSuffix(".git")
        }
        return if (REPO_REGEX.matches(candidate) && !candidate.contains("..")) candidate else null
    }

    fun isAllowedHttpsUrl(url: String, allowAnyGitHubAssetHost: Boolean = true): Boolean {
        return runCatching {
            val uri = java.net.URI(url)
            if (!"https".equals(uri.scheme, ignoreCase = true)) return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            if (!allowAnyGitHubAssetHost) return host == "api.github.com" || host == "github.com"
            host in ALLOWED_ASSET_HOSTS || host.endsWith(".githubusercontent.com")
        }.getOrDefault(false)
    }

    fun sanitizeFileName(raw: String, fallback: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_', '.')
        return cleaned.ifEmpty { fallback }.take(80)
    }

    fun compare(a: String, b: String): Int {
        val cleanA = a.trim().removePrefix("v").removePrefix("V")
        val cleanB = b.trim().removePrefix("v").removePrefix("V")
        if (cleanA.equals(cleanB, ignoreCase = true)) return 0

        val partsA = cleanA.split("-", limit = 2)
        val partsB = cleanB.split("-", limit = 2)
        val numsA = partsA[0].split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val numsB = partsB[0].split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(numsA.size, numsB.size)
        for (i in 0 until maxLen) {
            val va = numsA.getOrElse(i) { 0 }
            val vb = numsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }

        val preA = partsA.getOrNull(1)
        val preB = partsB.getOrNull(1)
        return when {
            preA == null && preB != null -> 1
            preA != null && preB == null -> -1
            preA != null && preB != null -> preA.compareTo(preB, ignoreCase = true)
            else -> 0
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatShortDate(iso: String): String {
        return if (iso.length >= 10) iso.take(10) else iso.ifBlank { "unknown" }
    }
}
