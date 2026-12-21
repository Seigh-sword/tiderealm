package com.example.launcher

import android.content.Context
import com.example.BuildConfig
import com.example.game.SettingsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * Full orchestrator for Tiderelealms Launcher:
 * - TDRB compressed binary storage & stats
 * - Per-profile GitHub repositories, Auto-Latest resolution, & version tag fetching
 * - Custom repository safety confirmation dialog & trust management
 * - In-app notification center + optional Android OS notifications
 * - Profile pinning, duplication, accent colors, notes, FPS/battery launch overrides
 * - Minecraft-style launch sequence into the Game Main Menu
 * - Dual .TDRB binary & .JSON config backup export/import
 */
class LauncherController(
    context: Context,
    private val scope: CoroutineScope,
    private val defaultWorldIdProvider: () -> String,
    private val onCreateWorld: (String) -> String,
    private val onSettingsImported: (SettingsState) -> Unit,
    private val onWorldsChanged: () -> Unit,
    private val onOpenGameMenu: (LaunchProfile) -> Unit
) {
    private val appContext = context.applicationContext
    val binaryStore = LauncherBinaryStore(context)
    private val updater = GitHubUpdater(context, binaryStore)
    val notifier = LauncherNotifier(context)
    val currentVersionTag: String = LauncherVersion.normalizeTag(BuildConfig.VERSION_NAME)

    private val _state = MutableStateFlow(LauncherUiState(currentVersionTag = currentVersionTag))
    val state: StateFlow<LauncherUiState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    private var launchJob: Job? = null
    private var notifCounter = 100

    fun initialize(currentSettings: SettingsState) {
        binaryStore.migrateLegacyJsonIfPresent()
        val cfg = binaryStore.loadConfig()
        val profiles = binaryStore.loadProfiles(currentVersionTag, defaultWorldIdProvider())
        val relMap = binaryStore.loadReleasesByProfile()
        val notifs = binaryStore.loadNotifications()
        binaryStore.saveSettingsMirror(currentSettings)
        val stats = binaryStore.computeBinaryStats()

        val initialNotifs = if (notifs.isEmpty()) {
            listOf(
                LauncherNotification(
                    id = "welcome",
                    title = "Tiderelealms Launcher Ready",
                    body = "Tracking ${LauncherConfig.DEFAULT_GITHUB_REPO} with TDRB binary storage.",
                    kind = "info"
                )
            ).also { binaryStore.saveNotifications(it) }
        } else notifs

        val defaultReleases = relMap[LauncherConfig.BUILT_IN_PROFILE_ID].orEmpty()
        val latest = computeLatestUpdate(defaultReleases, includePre = false)

        _state.value = LauncherUiState(
            currentVersionTag = currentVersionTag,
            config = cfg,
            profiles = profiles,
            releasesByProfile = relMap,
            notifications = initialNotifs,
            binaryStats = stats,
            latestUpdate = latest
        )

        if (!cfg.offlineMode && cfg.osNotificationsEnabled) {
            UpdateCheckJobService.schedule(appContext)
        } else {
            UpdateCheckJobService.cancel(appContext)
        }

        if (!cfg.offlineMode && cfg.autoCheckOnStart) {
            val defaultProf = profiles.firstOrNull { it.isBuiltIn } ?: profiles.firstOrNull()
            if (defaultProf != null) checkProfileUpdates(defaultProf.id, silentIfOffline = true)
        }
    }

    fun mirrorSettings(s: SettingsState) {
        binaryStore.saveSettingsMirror(s)
        refreshStats()
    }

    fun refreshStats() {
        _state.value = _state.value.copy(binaryStats = binaryStore.computeBinaryStats())
    }

    fun setOfflineMode(enabled: Boolean) {
        val cfg = _state.value.config.copy(offlineMode = enabled)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(config = cfg)
        if (enabled) UpdateCheckJobService.cancel(appContext)
        else if (cfg.osNotificationsEnabled) UpdateCheckJobService.schedule(appContext)
        pushNotification(
            title = if (enabled) "Offline Mode Enabled" else "Online Checks Enabled",
            body = if (enabled) "GitHub update checks paused." else "Ready to check GitHub Releases.",
            kind = "info"
        )
        refreshStats()
    }

    fun toggleAutoCheck() {
        val cfg = _state.value.config.copy(autoCheckOnStart = !_state.value.config.autoCheckOnStart)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(
            config = cfg,
            bannerMessage = "Auto-check on launch: ${if (cfg.autoCheckOnStart) "ON" else "OFF"}",
            bannerIsGood = true
        )
        refreshStats()
    }

    fun toggleOsNotifications(enabled: Boolean) {
        val cfg = _state.value.config.copy(osNotificationsEnabled = enabled)
        binaryStore.saveConfig(cfg)
        if (enabled && !cfg.offlineMode) UpdateCheckJobService.schedule(appContext)
        else UpdateCheckJobService.cancel(appContext)
        _state.value = _state.value.copy(
            config = cfg,
            bannerMessage = if (enabled) "Real Android update alerts enabled." else "OS alerts muted (in-app bell stays active).",
            bannerIsGood = true
        )
        if (enabled && notifier.hasPostPermission()) {
            notifier.postSimple(
                "Tiderelealms Updates Active",
                "You'll receive real Android alerts with changelogs whenever a new release drops.",
                LauncherNotifier.ID_TEST
            )
        }
        refreshStats()
    }

    fun sendTestNotification() {
        if (!notifier.hasPostPermission()) {
            setBanner("Grant Android notification permission first.", false)
            return
        }
        val latest = _state.value.latestUpdate
            ?: _state.value.releasesByProfile[LauncherConfig.BUILT_IN_PROFILE_ID]?.firstOrNull()
        notifier.postTestNotification(latest, currentVersionTag)
        setBanner("Test Android notification sent! Check your shade.", true)
    }

    fun openChangelog(profileId: String, release: GitHubRelease) {
        _state.value = _state.value.copy(
            activeChangelog = release,
            activeChangelogProfileId = profileId,
            showNotificationsSheet = false
        )
    }

    fun openLatestChangelog() {
        val sel = _state.value.selectedProfile
        val pid = sel?.id ?: LauncherConfig.BUILT_IN_PROFILE_ID
        val list = _state.value.releasesByProfile[pid].orEmpty()
            .ifEmpty { _state.value.releasesByProfile[LauncherConfig.BUILT_IN_PROFILE_ID].orEmpty() }
        val target = _state.value.latestUpdate
            ?: list.maxWithOrNull { a, b -> LauncherVersion.compare(a.tagName, b.tagName) }
        if (target != null) {
            openChangelog(pid, target)
        } else {
            val fallback = GitHubRelease(
                tagName = currentVersionTag,
                name = "Tiderelealms $currentVersionTag (Installed)",
                body = "- Built-in offline engine with 123 biomes & 150 bosses\n- TDRB compressed binary storage with character maps\n- Multi-repo Profiles with Auto-Latest & trust warnings\n- Real Android update notifications & changelog viewer\n- Full Character Studio & Bluetooth RFCOMM Co-op",
                publishedAt = "",
                prerelease = false,
                htmlUrl = "https://github.com/${LauncherConfig.DEFAULT_GITHUB_REPO}/releases",
                sourceRepo = LauncherConfig.DEFAULT_GITHUB_REPO
            )
            openChangelog(pid, fallback)
        }
    }

    fun openChangelogByTag(profileId: String?, tagName: String) {
        val pid = profileId ?: LauncherConfig.BUILT_IN_PROFILE_ID
        val relMap = binaryStore.loadReleasesByProfile()
        val found = relMap[pid]?.firstOrNull { it.tagName.equals(tagName, ignoreCase = true) }
            ?: relMap.values.flatten().firstOrNull { it.tagName.equals(tagName, ignoreCase = true) }
            ?: _state.value.releasesByProfile.values.flatten().firstOrNull { it.tagName.equals(tagName, ignoreCase = true) }
        if (found != null) {
            _state.value = _state.value.copy(
                releasesByProfile = if (relMap.isNotEmpty()) relMap else _state.value.releasesByProfile,
                activeChangelog = found,
                activeChangelogProfileId = pid,
                showNotificationsSheet = false
            )
        } else {
            openLatestChangelog()
        }
    }

    fun closeChangelog() {
        _state.value = _state.value.copy(activeChangelog = null, activeChangelogProfileId = null)
    }

    fun toggleLoadingTips() {
        val cfg = _state.value.config.copy(showLoadingTips = !_state.value.config.showLoadingTips)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(config = cfg)
        refreshStats()
    }

    fun resetLauncherDefaults() {
        val cfg = LauncherConfig(selectedProfileId = LauncherConfig.BUILT_IN_PROFILE_ID)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(config = cfg)
        pushNotification("Launcher Config Reset", "Default binary config restored (worlds untouched).", "warn")
        refreshStats()
    }

    fun toggleNotificationsSheet(show: Boolean) {
        _state.value = _state.value.copy(showNotificationsSheet = show)
    }

    fun markAllNotificationsRead() {
        val updated = _state.value.notifications.map { it.copy(read = true) }
        binaryStore.saveNotifications(updated)
        _state.value = _state.value.copy(notifications = updated)
        refreshStats()
    }

    fun clearNotifications() {
        binaryStore.saveNotifications(emptyList())
        _state.value = _state.value.copy(notifications = emptyList())
        refreshStats()
    }

    fun dismissNotification(id: String) {
        val updated = _state.value.notifications.filterNot { it.id == id }
        binaryStore.saveNotifications(updated)
        _state.value = _state.value.copy(notifications = updated)
        refreshStats()
    }

    // ---------------- Profile CRUD & Per-Profile Versioning ----------------

    fun selectProfile(profileId: String) {
        if (_state.value.profiles.none { it.id == profileId }) return
        val cfg = _state.value.config.copy(selectedProfileId = profileId)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(config = cfg)
        refreshStats()
    }

    fun requestCreateProfile(params: PendingProfileCreate) {
        val cleanRepo = LauncherVersion.normalizeRepo(params.repo)
        if (cleanRepo == null) {
            setBanner("Enter a valid GitHub repo like owner/repo.", false)
            return
        }
        val isOfficial = cleanRepo.equals(LauncherConfig.DEFAULT_GITHUB_REPO, ignoreCase = true)
        if (!isOfficial) {
            _state.value = _state.value.copy(
                trustPrompt = RepoTrustPrompt(
                    repo = cleanRepo,
                    profileName = params.name.ifBlank { cleanRepo.substringAfter('/') },
                    actionLabel = "TRUST & CREATE",
                    pendingCreateParams = params.copy(repo = cleanRepo)
                )
            )
            return
        }
        finalizeCreateProfile(params.copy(repo = cleanRepo), trusted = true)
    }

    private fun finalizeCreateProfile(params: PendingProfileCreate, trusted: Boolean) {
        val worldId = if (params.createNewWorld || params.worldId.isBlank()) {
            onCreateWorld(params.name.ifBlank { "Realm ${_state.value.profiles.size + 1}" })
        } else {
            params.worldId
        }
        val newProf = LaunchProfile(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            name = params.name.ifBlank { params.repo.substringAfter('/').ifBlank { "Custom Profile" } },
            repo = params.repo,
            versionTag = params.versionTag.ifBlank { LauncherConfig.AUTO_LATEST_TAG },
            resolvedVersionTag = currentVersionTag,
            worldId = worldId,
            isBuiltIn = false,
            trustedRepo = trusted,
            includePrereleases = params.includePrereleases,
            pinned = false,
            accentColor = params.accentColor,
            notes = params.notes.ifBlank { "Custom profile from ${params.repo}" },
            fpsOverride = params.fpsOverride,
            lowBatteryMode = params.lowBatteryMode,
            createdAt = System.currentTimeMillis()
        )
        val sorted = binaryStore.sortProfiles(_state.value.profiles + newProf)
        binaryStore.saveProfiles(sorted)
        val cfg = _state.value.config.copy(selectedProfileId = newProf.id)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(
            profiles = sorted,
            config = cfg,
            trustPrompt = null
        )
        pushNotification(
            title = "Profile Created",
            body = "${newProf.name} (${newProf.repo}) saved in binary store.",
            kind = "success"
        )
        refreshStats()
        if (!_state.value.config.offlineMode) {
            checkProfileUpdates(newProf.id, silentIfOffline = false)
        }
    }

    fun confirmTrustPrompt() {
        val prompt = _state.value.trustPrompt ?: return
        prompt.pendingCreateParams?.let {
            finalizeCreateProfile(it, trusted = true)
            return
        }
        val pid = prompt.pendingProfileId
        if (pid != null) {
            val updated = _state.value.profiles.map {
                if (it.id == pid) it.copy(trustedRepo = true) else it
            }
            binaryStore.saveProfiles(updated)
            _state.value = _state.value.copy(profiles = updated, trustPrompt = null)
            pushNotification("Custom Repo Trusted", "Fetching release tags from ${prompt.repo}.", "warn")
            checkProfileUpdates(pid, silentIfOffline = false)
        } else {
            _state.value = _state.value.copy(trustPrompt = null)
        }
    }

    fun dismissTrustPrompt() {
        _state.value = _state.value.copy(trustPrompt = null)
    }

    fun togglePinProfile(profileId: String) {
        val target = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        if (target.isBuiltIn) return
        val updated = binaryStore.sortProfiles(_state.value.profiles.map {
            if (it.id == profileId) it.copy(pinned = !it.pinned) else it
        })
        binaryStore.saveProfiles(updated)
        _state.value = _state.value.copy(profiles = updated)
        refreshStats()
    }

    fun duplicateProfile(profileId: String) {
        val src = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        val clone = src.copy(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            name = "${src.name.take(18)} Copy",
            isBuiltIn = false,
            pinned = false,
            launchCount = 0,
            lastLaunchedAt = 0L,
            createdAt = System.currentTimeMillis()
        )
        val updated = binaryStore.sortProfiles(_state.value.profiles + clone)
        binaryStore.saveProfiles(updated)
        val relMap = _state.value.releasesByProfile.toMutableMap()
        relMap[clone.id] = relMap[src.id].orEmpty()
        binaryStore.saveReleasesByProfile(relMap)
        _state.value = _state.value.copy(profiles = updated, releasesByProfile = relMap)
        pushNotification("Profile Duplicated", "Created '${clone.name}'.", "info")
        refreshStats()
    }

    fun updateProfileVersionTag(profileId: String, versionTag: String) {
        val updated = _state.value.profiles.map {
            if (it.id == profileId) it.copy(versionTag = versionTag) else it
        }
        binaryStore.saveProfiles(updated)
        _state.value = _state.value.copy(profiles = updated)
        val label = if (versionTag == LauncherConfig.AUTO_LATEST_TAG) "Auto-Latest" else versionTag
        setBanner("Profile version set to $label.", true)
        refreshStats()
    }

    fun updateProfilePrereleases(profileId: String) {
        val target = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        val updated = _state.value.profiles.map {
            if (it.id == profileId) it.copy(includePrereleases = !it.includePrereleases) else it
        }
        binaryStore.saveProfiles(updated)
        _state.value = _state.value.copy(profiles = updated)
        refreshStats()
        if (!_state.value.config.offlineMode) {
            checkProfileUpdates(profileId, silentIfOffline = true)
        }
    }

    fun updateProfileLaunchOptions(profileId: String, fpsOverride: Int, lowBatteryMode: Boolean) {
        val updated = _state.value.profiles.map {
            if (it.id == profileId) it.copy(fpsOverride = fpsOverride, lowBatteryMode = lowBatteryMode) else it
        }
        binaryStore.saveProfiles(updated)
        _state.value = _state.value.copy(profiles = updated)
        setBanner("Saved profile engine options.", true)
        refreshStats()
    }

    fun updateProfileRepo(profileId: String, rawRepo: String) {
        val target = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        if (target.isBuiltIn) {
            setBanner("Default profile always tracks ${LauncherConfig.DEFAULT_GITHUB_REPO}.", false)
            return
        }
        val clean = LauncherVersion.normalizeRepo(rawRepo)
        if (clean == null) {
            setBanner("Enter a valid repo like owner/repo.", false)
            return
        }
        val isOfficial = clean.equals(LauncherConfig.DEFAULT_GITHUB_REPO, ignoreCase = true)
        val updated = _state.value.profiles.map {
            if (it.id == profileId) it.copy(repo = clean, trustedRepo = isOfficial) else it
        }
        binaryStore.saveProfiles(updated)
        _state.value = _state.value.copy(profiles = updated)
        if (!isOfficial) {
            _state.value = _state.value.copy(
                trustPrompt = RepoTrustPrompt(
                    repo = clean,
                    profileName = target.name,
                    actionLabel = "TRUST & FETCH",
                    pendingProfileId = profileId
                )
            )
        } else {
            checkProfileUpdates(profileId, silentIfOffline = false)
        }
    }

    fun revokeProfileTrust(profileId: String) {
        val target = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        if (target.isBuiltIn || target.isDefaultRepo) return
        val updated = _state.value.profiles.map {
            if (it.id == profileId) it.copy(trustedRepo = false) else it
        }
        binaryStore.saveProfiles(updated)
        _state.value = _state.value.copy(profiles = updated)
        pushNotification("Repo Trust Revoked", "${target.repo} requires confirmation before next check.", "warn")
        refreshStats()
    }

    fun deleteProfile(profileId: String) {
        val target = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        if (target.isBuiltIn) {
            setBanner("Default official profile cannot be deleted.", false)
            return
        }
        val updated = _state.value.profiles.filterNot { it.id == profileId }
        val relMap = _state.value.releasesByProfile.toMutableMap().apply { remove(profileId) }
        binaryStore.saveProfiles(updated)
        binaryStore.saveReleasesByProfile(relMap)
        val nextId = if (_state.value.config.selectedProfileId == profileId) LauncherConfig.BUILT_IN_PROFILE_ID else _state.value.config.selectedProfileId
        val cfg = _state.value.config.copy(selectedProfileId = nextId)
        binaryStore.saveConfig(cfg)
        _state.value = _state.value.copy(profiles = updated, releasesByProfile = relMap, config = cfg)
        pushNotification("Profile Deleted", "Removed '${target.name}'.", "info")
        refreshStats()
    }

    // ---------------- Per-Profile Release Fetching & APK Management ----------------

    fun checkProfileUpdates(profileId: String, silentIfOffline: Boolean = false) {
        if (_state.value.config.offlineMode) {
            if (!silentIfOffline) setBanner("Offline Mode is ON. Disable it in Config to check GitHub.", false)
            return
        }
        val profile = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        if (!profile.isBuiltIn && !profile.isDefaultRepo && !profile.trustedRepo) {
            _state.value = _state.value.copy(
                trustPrompt = RepoTrustPrompt(
                    repo = profile.repo,
                    profileName = profile.name,
                    actionLabel = "TRUST & CHECK",
                    pendingProfileId = profile.id
                )
            )
            return
        }
        if (_state.value.isChecking) return

        _state.value = _state.value.copy(isCheckingProfileId = profileId)
        scope.launch {
            val existing = _state.value.releasesByProfile[profileId].orEmpty()
            val res = updater.fetchReleases(profile.repo, profile.includePrereleases, existing)
            when (res) {
                is FetchReleasesResult.Success -> {
                    val relMap = _state.value.releasesByProfile.toMutableMap()
                    relMap[profileId] = res.releases
                    binaryStore.saveReleasesByProfile(relMap)

                    val resolvedTag = if (profile.isAutoLatest) {
                        res.latestRelease?.tagName ?: currentVersionTag
                    } else profile.versionTag

                    val updatedProfiles = _state.value.profiles.map {
                        if (it.id == profileId) it.copy(resolvedVersionTag = resolvedTag, lastCheckedAt = System.currentTimeMillis()) else it
                    }
                    binaryStore.saveProfiles(updatedProfiles)

                    val defaultLatest = computeLatestUpdate(relMap[LauncherConfig.BUILT_IN_PROFILE_ID].orEmpty(), false)
                    val newerFound = res.latestRelease?.takeIf {
                        LauncherVersion.compare(it.tagName, currentVersionTag) > 0
                    }
                    val statusMsg = when {
                        newerFound != null -> "Update ${newerFound.tagName} available on ${res.repo}!"
                        res.releases.isEmpty() -> "Connected to ${res.repo} — no published releases yet."
                        else -> "Synced ${res.releases.size} tag(s) from ${res.repo}."
                    }
                    val newCfg = _state.value.config.copy(
                        lastCheckedAt = System.currentTimeMillis(),
                        lastStatus = statusMsg
                    )
                    binaryStore.saveConfig(newCfg)

                    _state.value = _state.value.copy(
                        isCheckingProfileId = null,
                        config = newCfg,
                        profiles = updatedProfiles,
                        releasesByProfile = relMap,
                        latestUpdate = defaultLatest,
                        bannerMessage = if (silentIfOffline && newerFound == null) "" else statusMsg,
                        bannerIsGood = true
                    )

                    if (newerFound != null) {
                        val notifKey = "${profile.id}:${newerFound.tagName}"
                        val shouldOsNotify = _state.value.config.osNotificationsEnabled &&
                            _state.value.config.lastNotifiedTag != notifKey
                        if (shouldOsNotify) {
                            notifier.postUpdateAvailable(profile.id, profile.name, newerFound)
                            val stampedCfg = _state.value.config.copy(lastNotifiedTag = notifKey)
                            binaryStore.saveConfig(stampedCfg)
                            _state.value = _state.value.copy(config = stampedCfg)
                        }
                        pushNotification(
                            title = "Update Available: ${newerFound.tagName}",
                            body = "${profile.name} (${res.repo}) — tap to view changelog.",
                            kind = "update",
                            skipOsPost = true
                        )
                    } else if (!silentIfOffline) {
                        pushNotification("Tags Synced", statusMsg, "info")
                    }
                    refreshStats()
                }
                is FetchReleasesResult.Error -> {
                    val newCfg = _state.value.config.copy(
                        lastCheckedAt = System.currentTimeMillis(),
                        lastStatus = res.message
                    )
                    binaryStore.saveConfig(newCfg)
                    _state.value = _state.value.copy(
                        isCheckingProfileId = null,
                        config = newCfg,
                        bannerMessage = if (silentIfOffline) "" else res.message,
                        bannerIsGood = false
                    )
                    if (!silentIfOffline) pushNotification("Update Check Failed", res.message, "error")
                    refreshStats()
                }
            }
        }
    }

    fun downloadRelease(profileId: String, release: GitHubRelease) {
        if (_state.value.config.offlineMode) {
            setBanner("Offline Mode is ON. Disable it in Config to download.", false)
            return
        }
        val profile = _state.value.profiles.firstOrNull { it.id == profileId } ?: return
        if (!profile.isBuiltIn && !profile.isDefaultRepo && !profile.trustedRepo) {
            _state.value = _state.value.copy(
                trustPrompt = RepoTrustPrompt(
                    repo = profile.repo,
                    profileName = profile.name,
                    actionLabel = "TRUST REPO",
                    pendingProfileId = profile.id
                )
            )
            return
        }
        if (downloadJob?.isActive == true) {
            setBanner("Cancel or finish the active download first.", false)
            return
        }

        downloadJob = scope.launch {
            _state.value = _state.value.copy(
                activeDownload = DownloadProgress(profileId, release.tagName, 0L, release.apkSizeBytes),
                bannerMessage = "Downloading ${release.tagName}...",
                bannerIsGood = true
            )
            val res = updater.downloadApk(profileId, release) { prog ->
                _state.value = _state.value.copy(activeDownload = prog)
            }
            when (res) {
                is DownloadApkResult.Success -> {
                    val relMap = _state.value.releasesByProfile.toMutableMap()
                    val updatedList = relMap[profileId].orEmpty().map {
                        if (it.tagName == release.tagName) res.release else it
                    }
                    relMap[profileId] = updatedList
                    binaryStore.saveReleasesByProfile(relMap)
                    _state.value = _state.value.copy(
                        releasesByProfile = relMap,
                        activeDownload = null,
                        bannerMessage = "${release.tagName} downloaded & SHA-256 verified!",
                        bannerIsGood = true
                    )
                    pushNotification(
                        title = "APK Downloaded",
                        body = "${release.tagName} (${profile.name}) is verified and ready to install.",
                        kind = "success"
                    )
                    refreshStats()
                }
                is DownloadApkResult.Error -> {
                    _state.value = _state.value.copy(
                        activeDownload = null,
                        bannerMessage = res.message,
                        bannerIsGood = false
                    )
                    pushNotification("Download Failed", res.message, "error")
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = _state.value.copy(
            activeDownload = null,
            bannerMessage = "Download cancelled.",
            bannerIsGood = true
        )
    }

    fun verifyReleaseIntegrity(profileId: String, release: GitHubRelease) {
        val file = File(release.localApkPath)
        if (!file.exists()) {
            setBanner("APK file missing — download again.", false)
            return
        }
        scope.launch {
            val actual = updater.verifySha256(file)
            val ok = release.expectedSha256.isBlank() || actual.equals(release.expectedSha256, ignoreCase = true)
            pushNotification(
                title = if (ok) "Integrity Verified" else "Integrity Warning",
                body = "${release.tagName} SHA-256: ${actual.take(16)}…",
                kind = if (ok) "success" else "error"
            )
            setBanner(if (ok) "SHA-256 verified: ${actual.take(14)}…" else "Checksum mismatch!", ok)
        }
    }

    fun installRelease(profileId: String, release: GitHubRelease) {
        val apk = File(release.localApkPath)
        if (release.localApkPath.isBlank() || !apk.exists()) {
            setBanner("Download ${release.tagName} APK first.", false)
            return
        }
        if (!updater.canRequestPackageInstalls()) {
            _state.value = _state.value.copy(
                needsInstallPermission = true,
                pendingInstallTag = release.tagName,
                pendingInstallProfileId = profileId,
                bannerMessage = "Allow 'Install unknown apps' to install ${release.tagName}.",
                bannerIsGood = false
            )
            return
        }
        val launched = updater.launchApkInstaller(apk)
        _state.value = _state.value.copy(
            needsInstallPermission = false,
            pendingInstallTag = null,
            pendingInstallProfileId = null,
            bannerMessage = if (launched) "Opening Android installer for ${release.tagName}…" else "Could not open installer.",
            bannerIsGood = launched
        )
    }

    fun openInstallPermissionSettings() {
        updater.openInstallPermissionSettings()
    }

    fun onResume() {
        // Reload notifications/releases in case background JobScheduler found an update
        val latestNotifs = binaryStore.loadNotifications()
        val latestRels = binaryStore.loadReleasesByProfile()
        if (latestNotifs.size != _state.value.notifications.size || latestRels != _state.value.releasesByProfile) {
            _state.value = _state.value.copy(
                notifications = latestNotifs,
                releasesByProfile = latestRels,
                latestUpdate = computeLatestUpdate(latestRels[LauncherConfig.BUILT_IN_PROFILE_ID].orEmpty(), false)
            )
        }
        val pendingTag = _state.value.pendingInstallTag ?: return
        val pendingProf = _state.value.pendingInstallProfileId ?: return
        if (updater.canRequestPackageInstalls()) {
            val rel = _state.value.releasesByProfile[pendingProf]?.firstOrNull { it.tagName == pendingTag }
            _state.value = _state.value.copy(
                needsInstallPermission = false,
                pendingInstallTag = null,
                pendingInstallProfileId = null
            )
            if (rel != null) installRelease(pendingProf, rel)
        }
    }

    fun deleteReleaseApk(profileId: String, release: GitHubRelease) {
        if (release.localApkPath.isNotBlank()) binaryStore.deleteApkFile(release.localApkPath)
        val relMap = _state.value.releasesByProfile.toMutableMap()
        relMap[profileId] = relMap[profileId].orEmpty().map {
            if (it.tagName == release.tagName) it.copy(localApkPath = "", localSha256 = "") else it
        }
        binaryStore.saveReleasesByProfile(relMap)
        _state.value = _state.value.copy(releasesByProfile = relMap)
        setBanner("Removed APK cache for ${release.tagName}.", true)
        refreshStats()
    }

    fun openReleaseBrowser(release: GitHubRelease) {
        if (!updater.openReleaseInBrowser(release.htmlUrl)) {
            setBanner("Cannot open release URL.", false)
        }
    }

    // ---------------- Minecraft-style Launch Into Game Main Menu ----------------

    fun startLaunchSequence(profile: LaunchProfile) {
        if (_state.value.isLaunching) return

        // If user specifically pinned a newer downloaded APK tag on a profile, offer installer handoff
        val targetTag = if (profile.isAutoLatest) profile.resolvedVersionTag.ifBlank { currentVersionTag } else profile.versionTag
        val matchingRelease = _state.value.releasesByProfile[profile.id]?.firstOrNull {
            LauncherVersion.compare(it.tagName, targetTag) == 0
        }
        if (!profile.isBuiltIn && matchingRelease != null && matchingRelease.isDownloaded &&
            LauncherVersion.compare(matchingRelease.tagName, currentVersionTag) > 0
        ) {
            installRelease(profile.id, matchingRelease)
            return
        }

        launchJob?.cancel()
        launchJob = scope.launch {
            val tip = if (_state.value.config.showLoadingTips) LauncherVersion.LAUNCH_TIPS.random() else ""
            _state.value = _state.value.copy(isLaunching = true, launchProgress = 0f, launchTip = tip)
            for (i in 1..12) {
                delay(42L)
                _state.value = _state.value.copy(launchProgress = i / 12f)
            }
            val now = System.currentTimeMillis()
            val updatedProfiles = _state.value.profiles.map {
                if (it.id == profile.id) it.copy(lastLaunchedAt = now, launchCount = it.launchCount + 1) else it
            }
            binaryStore.saveProfiles(binaryStore.sortProfiles(updatedProfiles))
            val cfg = _state.value.config.copy(selectedProfileId = profile.id)
            binaryStore.saveConfig(cfg)
            _state.value = _state.value.copy(
                profiles = binaryStore.sortProfiles(updatedProfiles),
                config = cfg,
                isLaunching = false,
                launchProgress = 0f
            )
            refreshStats()
            onOpenGameMenu(profile)
        }
    }

    // ---------------- Binary .TDRB & Optional .JSON Backups ----------------

    fun exportBinaryBackup(): ByteArray {
        val bytes = binaryStore.exportBinaryBundle()
        pushNotification("Binary Backup Exported", "Saved ${LauncherVersion.formatBytes(bytes.size.toLong())} .TDRB archive.", "success")
        return bytes
    }

    fun exportJsonBackup(): String {
        val json = binaryStore.exportJsonBundle()
        pushNotification("Config JSON Exported", "Exported readable configuration bundle.", "info")
        return json
    }

    fun importBinaryBackup(bytes: ByteArray) {
        applyImportResult(binaryStore.importBinaryBundle(bytes))
    }

    fun importJsonBackup(raw: String) {
        applyImportResult(binaryStore.importJsonBundle(raw))
    }

    private fun applyImportResult(res: LauncherBinaryStore.ImportResult) {
        if (res.success) {
            val cfg = binaryStore.loadConfig()
            val profiles = binaryStore.loadProfiles(currentVersionTag, defaultWorldIdProvider())
            val relMap = binaryStore.loadReleasesByProfile()
            val notifs = binaryStore.loadNotifications()
            res.importedSettings?.let(onSettingsImported)
            onWorldsChanged()
            _state.value = _state.value.copy(
                config = cfg,
                profiles = profiles,
                releasesByProfile = relMap,
                notifications = notifs,
                latestUpdate = computeLatestUpdate(relMap[LauncherConfig.BUILT_IN_PROFILE_ID].orEmpty(), false),
                bannerMessage = res.summary,
                bannerIsGood = true
            )
            pushNotification("Backup Restored", res.summary, "success")
            refreshStats()
        } else {
            setBanner(res.summary, false)
            pushNotification("Backup Import Failed", res.summary, "error")
        }
    }

    fun clearApkAndReleaseCache() {
        val count = binaryStore.clearAllApksAndReleaseCache()
        _state.value = _state.value.copy(
            releasesByProfile = emptyMap(),
            latestUpdate = null
        )
        pushNotification("Cache Cleared", "Removed $count cached APK file(s).", "info")
        refreshStats()
    }

    private fun pushNotification(title: String, body: String, kind: String, skipOsPost: Boolean = false) {
        val item = LauncherNotification(
            id = "n_${UUID.randomUUID().toString().take(8)}",
            title = title,
            body = body,
            kind = kind,
            timestamp = System.currentTimeMillis(),
            read = false
        )
        val list = (listOf(item) + _state.value.notifications).take(40)
        binaryStore.saveNotifications(list)
        _state.value = _state.value.copy(notifications = list)
        if (!skipOsPost && _state.value.config.osNotificationsEnabled && (kind == "update" || kind == "success")) {
            notifier.postSimple(title, body, ++notifCounter)
        }
    }

    private fun computeLatestUpdate(releases: List<GitHubRelease>, includePre: Boolean): GitHubRelease? {
        return releases
            .filter { includePre || !it.prerelease }
            .filter { LauncherVersion.compare(it.tagName, currentVersionTag) > 0 }
            .maxWithOrNull { a, b -> LauncherVersion.compare(a.tagName, b.tagName) }
    }

    private fun setBanner(msg: String, good: Boolean) {
        _state.value = _state.value.copy(bannerMessage = msg, bannerIsGood = good)
    }
}
