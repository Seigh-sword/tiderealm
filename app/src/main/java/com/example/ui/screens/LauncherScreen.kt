package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.HudSnapshot
import com.example.R
import com.example.game.Appearance
import com.example.game.CoreData
import com.example.game.GameMath
import com.example.game.GameRenderer
import com.example.game.SettingsState
import com.example.game.WorldMeta
import com.example.launcher.DownloadProgress
import com.example.launcher.GitHubRelease
import com.example.launcher.LaunchProfile
import com.example.launcher.LauncherConfig
import com.example.launcher.LauncherNotification
import com.example.launcher.LauncherUiState
import com.example.launcher.LauncherVersion
import com.example.launcher.PendingProfileCreate
import com.example.launcher.RepoTrustPrompt
import com.example.ui.components.PixelBar
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelDivider
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelLauncherIcon
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelText
import com.example.ui.components.PxIcon
import com.example.ui.components.pixelFrame
import com.example.ui.theme.BodyFont
import com.example.ui.theme.LocalTiderPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TiderelealmsLauncherScreen(
    state: LauncherUiState,
    hud: HudSnapshot,
    settings: SettingsState,
    ttsReady: Boolean,
    ttsStatus: String,
    appearance: Appearance,
    worlds: List<WorldMeta>,
    onQuickAppearance: (Appearance) -> Unit,
    onOpenStudio: () -> Unit,
    onLaunchProfile: (LaunchProfile) -> Unit,
    onSelectProfile: (String) -> Unit,
    onRequestCreateProfile: (PendingProfileCreate) -> Unit,
    onConfirmTrust: () -> Unit,
    onDismissTrust: () -> Unit,
    onTogglePin: (String) -> Unit,
    onDuplicateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onUpdateProfileRepo: (String, String) -> Unit,
    onUpdateProfileVersionTag: (String, String) -> Unit,
    onToggleProfilePrereleases: (String) -> Unit,
    onUpdateProfileLaunchOpts: (String, Int, Boolean) -> Unit,
    onRevokeTrust: (String) -> Unit,
    onCheckProfileUpdates: (String) -> Unit,
    onDownloadRelease: (String, GitHubRelease) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallRelease: (String, GitHubRelease) -> Unit,
    onVerifyRelease: (String, GitHubRelease) -> Unit,
    onOpenInstallSettings: () -> Unit,
    onDeleteReleaseApk: (String, GitHubRelease) -> Unit,
    onOpenReleaseBrowser: (GitHubRelease) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearNotifications: () -> Unit,
    onDismissNotification: (String) -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onTestVoice: (String, String) -> Unit,
    onToggleAutoCheck: () -> Unit,
    onSetOfflineMode: (Boolean) -> Unit,
    onToggleOsNotifications: (Boolean) -> Unit,
    onToggleLoadingTips: () -> Unit,
    onResetLauncherDefaults: () -> Unit,
    onClearApkCache: () -> Unit,
    onExportBinary: () -> ByteArray,
    onImportBinary: (ByteArray) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Unit,
    onOpenLatestChangelog: () -> Unit,
    onOpenChangelog: (String, GitHubRelease) -> Unit,
    onCloseChangelog: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    val p = LocalTiderPalette.current
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0 = PLAY, 1 = PROFILES, 2 = CONFIG

    val osNotifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleOsNotifications(granted)
    }

    LaunchedEffect(Unit) {
        if (state.config.osNotificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                osNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    BackHandler(
        enabled = state.activeChangelog != null || state.showNotificationsSheet || state.trustPrompt != null || tab != 0
    ) {
        when {
            state.activeChangelog != null -> onCloseChangelog()
            state.trustPrompt != null -> onDismissTrust()
            state.showNotificationsSheet -> onToggleNotifications(false)
            tab != 0 -> tab = 0
        }
    }

    val selectedProfile = state.selectedProfile

    Box(modifier = Modifier.fillMaxSize().background(p.bg)) {
        if (tab == 0) {
            Image(
                painter = painterResource(R.drawable.img_keyart),
                contentDescription = "Tiderelealms harbor background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.50f
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xDC060B17), Color(0x9A060B17), Color(0xEB060B17))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Sleek 3-Tab Top Bar with Custom Pixel-Art Icons & Notification Bell
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PixelLauncherIcon(PxIcon.ROCKET, size = 24.dp, contentDescription = "Tiderelealms Launcher")
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PixelText("TIDERELEALMS LAUNCHER", color = p.gold, size = 9.5.sp, maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            PixelText(
                                if (state.config.offlineMode) "OFFLINE" else "TDRB v1 · ${state.binaryStats.savedPercent}% COMP",
                                color = if (state.config.offlineMode) p.danger else p.good,
                                size = 5.4.sp,
                                maxLines = 1
                            )
                            PixelText("· ${state.currentVersionTag}", color = p.textMuted, size = 5.4.sp, maxLines = 1)
                        }
                    }
                }

                LauncherTabBtn("PLAY", PxIcon.PLAY, tab == 0, false, { tab = 0 }, "launcher_tab_play")
                LauncherTabBtn("PROFILES", PxIcon.PROFILES, tab == 1, state.latestUpdate != null, { tab = 1 }, "launcher_tab_profiles")
                LauncherTabBtn("CONFIG", PxIcon.CONFIG, tab == 2, false, { tab = 2 }, "launcher_tab_config")

                // In-app Notification Bell Button
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pixelFrame(
                            fill = if (state.unreadCount > 0) Color(0xFF3A2C12) else Color(0xFF1A2847),
                            border = if (state.unreadCount > 0) p.gold else PixelInk,
                            borderWidth = 2.dp,
                            shadowOffset = 2.dp
                        )
                        .clickable { onToggleNotifications(true) }
                        .testTag("launcher_notifications_button"),
                    contentAlignment = Alignment.Center
                ) {
                    PixelLauncherIcon(
                        if (state.unreadCount > 0) PxIcon.BELL_ALERT else PxIcon.BELL,
                        size = 20.dp,
                        contentDescription = "Notifications"
                    )
                    if (state.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .background(p.danger)
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        ) {
                            PixelText("${state.unreadCount.coerceAtMost(9)}", color = Color.White, size = 5.5.sp, shadow = false)
                        }
                    }
                }
            }

            // Optional banner message
            if (state.bannerMessage.isNotBlank()) {
                PixelPanel(
                    fill = if (state.bannerIsGood) Color(0xEE133022) else Color(0xEE3A1822),
                    border = if (state.bannerIsGood) p.good else p.danger,
                    borderWidth = 1.5.dp,
                    shadowOffset = 0.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PixelText(
                            state.bannerMessage,
                            color = if (state.bannerIsGood) p.good else Color(0xFFFFB4B4),
                            size = 6.2.sp,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.needsInstallPermission) {
                            Spacer(Modifier.width(8.dp))
                            PixelButton(
                                text = "ALLOW",
                                fill = p.gold,
                                textColor = PixelInk,
                                fontSize = 6.sp,
                                minHeight = 48.dp,
                                onClick = onOpenInstallSettings,
                                modifier = Modifier.width(82.dp)
                            )
                        }
                    }
                }
            }

            when (tab) {
                0 -> LauncherPlayTab(
                    state = state,
                    hud = hud,
                    appearance = appearance,
                    selectedProfile = selectedProfile,
                    worlds = worlds,
                    onQuickAppearance = onQuickAppearance,
                    onOpenStudio = onOpenStudio,
                    onLaunchProfile = onLaunchProfile,
                    onSelectProfile = onSelectProfile,
                    onCheckUpdates = {
                        val pid = selectedProfile?.id ?: LauncherConfig.BUILT_IN_PROFILE_ID
                        onCheckProfileUpdates(pid)
                    },
                    onOpenProfiles = { tab = 1 },
                    onOpenLatestChangelog = onOpenLatestChangelog
                )
                1 -> LauncherProfilesTab(
                    state = state,
                    worlds = worlds,
                    onSelectProfile = onSelectProfile,
                    onRequestCreateProfile = onRequestCreateProfile,
                    onTogglePin = onTogglePin,
                    onDuplicateProfile = onDuplicateProfile,
                    onDeleteProfile = onDeleteProfile,
                    onUpdateProfileRepo = onUpdateProfileRepo,
                    onUpdateProfileVersionTag = onUpdateProfileVersionTag,
                    onToggleProfilePrereleases = onToggleProfilePrereleases,
                    onUpdateProfileLaunchOpts = onUpdateProfileLaunchOpts,
                    onRevokeTrust = onRevokeTrust,
                    onCheckProfileUpdates = onCheckProfileUpdates,
                    onDownloadRelease = onDownloadRelease,
                    onCancelDownload = onCancelDownload,
                    onInstallRelease = onInstallRelease,
                    onVerifyRelease = onVerifyRelease,
                    onDeleteReleaseApk = onDeleteReleaseApk,
                    onOpenReleaseBrowser = onOpenReleaseBrowser,
                    onOpenChangelog = onOpenChangelog,
                    onLaunchProfile = onLaunchProfile
                )
                else -> LauncherConfigTab(
                    state = state,
                    settings = settings,
                    ttsReady = ttsReady,
                    ttsStatus = ttsStatus,
                    onUpdateSettings = onUpdateSettings,
                    onTestVoice = onTestVoice,
                    onToggleAutoCheck = onToggleAutoCheck,
                    onSetOfflineMode = onSetOfflineMode,
                    onToggleOsNotifications = onToggleOsNotifications,
                    onSendTestNotification = onSendTestNotification,
                    onToggleLoadingTips = onToggleLoadingTips,
                    onResetLauncherDefaults = onResetLauncherDefaults,
                    onClearApkCache = onClearApkCache,
                    onExportBinary = onExportBinary,
                    onImportBinary = onImportBinary,
                    onExportJson = onExportJson,
                    onImportJson = onImportJson
                )
            }
        }

        // In-App Notification Center Modal
        if (state.showNotificationsSheet) {
            NotificationsModal(
                notifications = state.notifications,
                onMarkAllRead = onMarkAllRead,
                onClearAll = onClearNotifications,
                onDismissItem = onDismissNotification,
                onClose = { onToggleNotifications(false) }
            )
        }

        // Full Release Changelog Modal
        state.activeChangelog?.let { rel ->
            val pid = state.activeChangelogProfileId ?: selectedProfile?.id ?: LauncherConfig.BUILT_IN_PROFILE_ID
            ChangelogModal(
                release = rel,
                currentVersionTag = state.currentVersionTag,
                activeDownload = state.activeDownload?.takeIf { it.profileId == pid && it.tagName == rel.tagName },
                offlineMode = state.config.offlineMode,
                onDownload = { onDownloadRelease(pid, rel) },
                onCancelDownload = onCancelDownload,
                onInstall = { onInstallRelease(pid, rel) },
                onOpenBrowser = { onOpenReleaseBrowser(rel) },
                onClose = onCloseChangelog
            )
        }

        // Custom Third-Party Repository Safety Warning Dialog
        state.trustPrompt?.let { prompt ->
            CustomRepoWarningModal(
                prompt = prompt,
                onConfirm = onConfirmTrust,
                onCancel = onDismissTrust
            )
        }
    }
}

@Composable
private fun LauncherTabBtn(
    label: String,
    icon: PxIcon,
    selected: Boolean,
    badge: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val p = LocalTiderPalette.current
    Box(
        modifier = Modifier
            .height(48.dp)
            .width(if (label == "PROFILES") 108.dp else 90.dp)
            .pixelFrame(
                fill = if (selected) p.gold else Color(0xFF1A2847),
                border = if (selected) PixelInk else Color(0xFF0A1120),
                borderWidth = 2.dp,
                shadowOffset = if (selected) 0.dp else 2.dp,
                showShadow = !selected
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            PixelLauncherIcon(
                icon = icon,
                size = 15.dp,
                tint = if (selected) PixelInk else p.primary
            )
            PixelText(
                label,
                color = if (selected) PixelInk else p.text,
                size = 6.3.sp,
                shadow = !selected,
                maxLines = 1
            )
        }
        if (badge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(8.dp)
                    .background(p.danger)
            )
        }
    }
}

@Composable
private fun LauncherPlayTab(
    state: LauncherUiState,
    hud: HudSnapshot,
    appearance: Appearance,
    selectedProfile: LaunchProfile?,
    worlds: List<WorldMeta>,
    onQuickAppearance: (Appearance) -> Unit,
    onOpenStudio: () -> Unit,
    onLaunchProfile: (LaunchProfile) -> Unit,
    onSelectProfile: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenLatestChangelog: () -> Unit
) {
    val p = LocalTiderPalette.current
    val renderer = remember { GameRenderer() }
    val activeWorld = worlds.firstOrNull { it.id == selectedProfile?.worldId } ?: worlds.firstOrNull()
    var heroFlip by remember { mutableStateOf(false) }
    var walkAnim by remember { mutableStateOf(true) }

    val animTransition = rememberInfiniteTransition(label = "hero_idle")
    val animTime by animTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "hero_t"
    )

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Integrated Character Studio directly inside the Launcher!
        PixelPanel(
            fill = Color(0xDD101A2F),
            border = p.secondary,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.weight(1.05f).fillMaxHeight()
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelLauncherIcon(PxIcon.STUDIO, size = 18.dp)
                        PixelText("CHARACTER STUDIO", color = p.secondary, size = 8.sp)
                    }
                    PixelChip(appearance.heroName.ifBlank { "HERO" }.uppercase(), color = p.gold, fontSize = 5.6.sp)
                }

                // Live animated hero stage
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .pixelFrame(fill = Color(0xFF0A1224), border = p.border, shadowOffset = 0.dp, showShadow = false)
                            .clickable { heroFlip = !heroFlip },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            renderer.drawHeroVisual(
                                drawContext.canvas.nativeCanvas,
                                appearance,
                                size.width * 0.5f,
                                size.height * 0.62f,
                                zoom = 1.45f,
                                time = if (walkAnim) animTime else 0f,
                                flip = heroFlip
                            )
                        }
                        PixelText("TAP FLIP", color = p.textMuted, size = 4.8.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
                    }

                    // Direct inline quick-customization controls
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelText("OUTFIT", color = p.textMuted, size = 5.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            CoreData.OUTFIT_COLORS.take(5).forEachIndexed { idx, (_, col) ->
                                val sel = appearance.outfit == idx && appearance.outfitColor == 0
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .pixelFrame(
                                            fill = Color(col),
                                            border = if (sel) p.gold else PixelInk,
                                            borderWidth = if (sel) 2.5.dp else 1.5.dp,
                                            shadowOffset = 0.dp,
                                            showShadow = false
                                        )
                                        .clickable { onQuickAppearance(appearance.copy(outfit = idx, outfitColor = 0)) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            PixelButton(
                                text = "HAT ${appearance.hat + 1}",
                                fill = Color(0xFF24365C),
                                fontSize = 5.8.sp,
                                minHeight = 48.dp,
                                onClick = {
                                    val next = (appearance.hat + 1) % CoreData.HAT_STYLES.size
                                    onQuickAppearance(appearance.copy(hat = next))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PixelButton(
                                text = "CAPE ${appearance.capeStyle}",
                                fill = Color(0xFF332652),
                                fontSize = 5.8.sp,
                                minHeight = 48.dp,
                                onClick = {
                                    val next = (appearance.capeStyle + 1) % CoreData.CAPE_STYLES.size
                                    onQuickAppearance(appearance.copy(capeStyle = next))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            PixelButton(
                                text = if (walkAnim) "ANIM:ON" else "IDLE",
                                fill = if (walkAnim) Color(0xFF1F5E46) else Color(0xFF25324B),
                                fontSize = 5.6.sp,
                                minHeight = 48.dp,
                                onClick = { walkAnim = !walkAnim },
                                modifier = Modifier.weight(1f)
                            )
                            PixelButton(
                                text = "FULL STUDIO",
                                fill = p.secondary,
                                textColor = PixelInk,
                                fontSize = 5.6.sp,
                                minHeight = 48.dp,
                                onClick = onOpenStudio,
                                modifier = Modifier.weight(1.25f).testTag("launcher_full_studio_button")
                            )
                        }
                    }
                }

                PixelDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PixelText("LV ${activeWorld?.level ?: hud.level} · DEPTH ${activeWorld?.depth ?: hud.depth}", color = p.text, size = 6.sp)
                    PixelText("${GameMath.fmt(activeWorld?.gold ?: hud.gold)}g · ${activeWorld?.bosses ?: hud.defeatedBosses}/150 BOSSES", color = p.gold, size = 6.sp)
                }
            }
        }

        // Right: Active Profile + Minecraft-style LAUNCH into Game Main Menu (zero shortcut clutter!)
        PixelPanel(
            fill = Color(0xDD0E182D),
            border = selectedProfile?.let { Color(it.accentColor) } ?: p.gold,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.weight(0.95f).fillMaxHeight()
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                // Active Profile & Update Banner
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            PixelLauncherIcon(
                                icon = if (selectedProfile?.isBuiltIn == true || selectedProfile?.trustedRepo == true) PxIcon.SHIELD_OK else PxIcon.SHIELD_WARN,
                                size = 16.dp
                            )
                            PixelText((selectedProfile?.name ?: "TIDEREALMS").uppercase(), color = p.gold, size = 8.sp, maxLines = 1)
                        }
                        if (selectedProfile?.pinned == true) PixelLauncherIcon(PxIcon.PIN, size = 14.dp)
                    }

                    val tagDisplay = if (selectedProfile?.isAutoLatest == true) {
                        "AUTO · ${selectedProfile.resolvedVersionTag.ifBlank { state.currentVersionTag }}"
                    } else selectedProfile?.versionTag ?: state.currentVersionTag

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelChip(tagDisplay, color = p.primary, fontSize = 5.6.sp)
                        PixelChip("${selectedProfile?.launchCount ?: 0} RUNS", color = p.textMuted, fontSize = 5.4.sp)
                    }
                    PixelText(
                        selectedProfile?.repo ?: LauncherConfig.DEFAULT_GITHUB_REPO,
                        color = p.textMuted,
                        size = 5.6.sp,
                        maxLines = 1
                    )
                }

                // Update Status Chip (tappable to open Profiles)
                val statusText = when {
                    state.config.offlineMode -> "OFFLINE MODE ENABLED"
                    state.isChecking -> "CHECKING GITHUB RELEASES..."
                    state.latestUpdate != null -> "UPDATE READY: ${state.latestUpdate.tagName}"
                    else -> "UP TO DATE · TAP TO MANAGE"
                }
                val statusColor = when {
                    state.config.offlineMode -> p.danger
                    state.latestUpdate != null -> p.gold
                    state.isChecking -> p.primary
                    else -> p.good
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(fill = Color(0xFF0A1120), border = statusColor, borderWidth = 1.5.dp, shadowOffset = 0.dp, showShadow = false)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { onOpenProfiles() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelLauncherIcon(if (state.config.offlineMode) PxIcon.WIFI_OFF else PxIcon.SPARK, size = 14.dp)
                        PixelText(statusText, color = statusColor, size = 5.6.sp, maxLines = 2, modifier = Modifier.weight(1f))
                    }
                    PixelButton(
                        text = "CHANGELOG",
                        fill = if (state.latestUpdate != null) p.gold else Color(0xFF233252),
                        textColor = if (state.latestUpdate != null) PixelInk else p.text,
                        fontSize = 5.4.sp,
                        minHeight = 48.dp,
                        onClick = onOpenLatestChangelog,
                        modifier = Modifier.width(96.dp).testTag("launcher_changelog_button")
                    )
                }

                // Quick Profile Switcher Row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.profiles.take(3).forEach { prof ->
                        val active = prof.id == selectedProfile?.id
                        PixelButton(
                            text = prof.name.take(8).uppercase(),
                            fill = if (active) Color(prof.accentColor) else Color(0xFF1D2C4D),
                            textColor = if (active) PixelInk else p.text,
                            fontSize = 5.6.sp,
                            minHeight = 48.dp,
                            onClick = { onSelectProfile(prof.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Primary Minecraft-style LAUNCH action
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.isLaunching) {
                        PixelBar(
                            fraction = state.launchProgress,
                            fillColor = p.good,
                            label = "OPENING MAIN MENU...",
                            height = 20.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (state.launchTip.isNotBlank()) {
                            PixelText(state.launchTip, color = p.primary, size = 5.4.sp, maxLines = 2)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            PixelButton(
                                text = "LAUNCH",
                                sprite = "play",
                                fill = p.gold,
                                textColor = PixelInk,
                                fontSize = 10.sp,
                                minHeight = 56.dp,
                                onClick = { selectedProfile?.let(onLaunchProfile) },
                                modifier = Modifier.weight(1.5f).testTag("launcher_launch_button")
                            )
                            PixelButton(
                                text = if (state.isChecking) "..." else "CHECK",
                                fill = Color(0xFF1C4C5C),
                                fontSize = 6.8.sp,
                                minHeight = 56.dp,
                                enabled = !state.isChecking && !state.config.offlineMode,
                                onClick = onCheckUpdates,
                                modifier = Modifier.weight(0.8f).testTag("launcher_check_updates_button")
                            )
                        }
                        PixelText(
                            "OPENS GAME MAIN MENU (WORLDS, CO-OP & CONFIG)",
                            color = p.textMuted,
                            size = 5.2.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsModal(
    notifications: List<LauncherNotification>,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onDismissItem: (String) -> Unit,
    onClose: () -> Unit
) {
    val p = LocalTiderPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA040812))
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        PixelPanel(
            fill = p.surface,
            border = p.gold,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.84f)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelLauncherIcon(PxIcon.BELL_ALERT, size = 18.dp)
                        PixelText("NOTIFICATIONS (${notifications.size})", color = p.gold, size = 9.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton("READ ALL", fill = Color(0xFF1F4D3F), fontSize = 5.8.sp, minHeight = 48.dp, onClick = onMarkAllRead, modifier = Modifier.width(86.dp))
                        PixelButton("CLEAR", fill = Color(0xFF6B1E2A), fontSize = 5.8.sp, minHeight = 48.dp, onClick = onClearAll, modifier = Modifier.width(68.dp))
                        PixelButton("X", fill = Color(0xFF2B3A5E), fontSize = 7.sp, minHeight = 48.dp, onClick = onClose, modifier = Modifier.width(48.dp))
                    }
                }
                PixelDivider()

                if (notifications.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelLauncherIcon(PxIcon.BELL, size = 32.dp)
                            PixelText("NO NOTIFICATIONS YET", color = p.textMuted, size = 7.5.sp)
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(notifications, key = { it.id }) { n ->
                            val icon = when (n.kind) {
                                "update" -> PxIcon.SPARK
                                "success" -> PxIcon.CHECK
                                "warn" -> PxIcon.SHIELD_WARN
                                "error" -> PxIcon.CLOSE
                                else -> PxIcon.BELL
                            }
                            val timeStr = SimpleDateFormat("MMM d HH:mm", Locale.US).format(Date(n.timestamp))
                            PixelPanel(
                                fill = if (n.read) p.card else Color(0xFF1F3258),
                                border = if (n.read) PixelInk else p.primary,
                                borderWidth = 1.5.dp,
                                shadowOffset = 0.dp,
                                contentPadding = PaddingValues(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PixelLauncherIcon(icon, size = 18.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            PixelText(n.title.uppercase(), color = if (n.read) p.text else p.gold, size = 6.5.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                            PixelText(timeStr, color = p.textMuted, size = 5.2.sp)
                                        }
                                        PixelText(n.body, color = p.textMuted, size = 5.8.sp, maxLines = 2)
                                    }
                                    PixelButton("X", fill = Color(0xFF2B334D), fontSize = 5.8.sp, minHeight = 48.dp, onClick = { onDismissItem(n.id) }, modifier = Modifier.width(48.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomRepoWarningModal(
    prompt: RepoTrustPrompt,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val p = LocalTiderPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC8050812))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        PixelPanel(
            fill = Color(0xFF1C1620),
            border = p.danger,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth(0.62f)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelLauncherIcon(PxIcon.SHIELD_WARN, size = 26.dp)
                    PixelText("CUSTOM SOURCE WARNING", color = p.danger, size = 9.sp)
                }
                PixelDivider(color = p.danger.copy(alpha = 0.45f))
                PixelText("Profile: ${prompt.profileName}", color = p.gold, size = 7.sp)
                PixelText("Source: github.com/${prompt.repo}", color = p.primary, size = 6.5.sp)
                PixelText(
                    "External repositories are not verified by Tiderelealms. Only continue if you trust the owner and understand that third-party APKs carry security and privacy risks.",
                    color = p.text,
                    size = 6.sp,
                    maxLines = 4
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PixelButton(
                        text = "CANCEL",
                        fill = Color(0xFF28324D),
                        fontSize = 7.sp,
                        minHeight = 48.dp,
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    )
                    PixelButton(
                        text = prompt.actionLabel,
                        fill = p.danger,
                        textColor = Color.White,
                        fontSize = 6.8.sp,
                        minHeight = 48.dp,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1.2f).testTag("confirm_custom_repo_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangelogModal(
    release: GitHubRelease,
    currentVersionTag: String,
    activeDownload: DownloadProgress?,
    offlineMode: Boolean,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenBrowser: () -> Unit,
    onClose: () -> Unit
) {
    val p = LocalTiderPalette.current
    val isNewer = LauncherVersion.compare(release.tagName, currentVersionTag) > 0
    val formattedNotes = remember(release.body) {
        val raw = release.body.trim()
        if (raw.isBlank()) {
            "No changelog notes were attached to this release."
        } else {
            raw.lines()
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBA040812))
            .clickable { onClose() },
        contentAlignment = Alignment.Center
    ) {
        PixelPanel(
            fill = p.surface,
            border = if (isNewer) p.gold else p.primary,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.84f)
                .clickable(enabled = false) {}
                .testTag("changelog_modal")
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        PixelLauncherIcon(PxIcon.SPARK, size = 20.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            PixelText("CHANGELOG · ${release.tagName}", color = if (isNewer) p.gold else p.primary, size = 8.5.sp, maxLines = 1)
                            PixelText(
                                buildString {
                                    append(release.name.ifBlank { release.tagName })
                                    if (release.publishedAt.isNotBlank()) append(" · ${LauncherVersion.formatShortDate(release.publishedAt)}")
                                },
                                color = p.textMuted,
                                size = 5.4.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isNewer) PixelChip("UPDATE", color = p.gold, fontSize = 5.sp)
                        if (release.prerelease) PixelChip("PRE", color = p.secondary, fontSize = 5.sp)
                        if (release.isDownloaded) PixelChip("SAVED", color = p.good, fontSize = 5.sp)
                        PixelButton(
                            text = "X",
                            fill = Color(0xFF2B3A5E),
                            fontSize = 7.sp,
                            minHeight = 48.dp,
                            onClick = onClose,
                            modifier = Modifier.width(48.dp).testTag("changelog_close_button")
                        )
                    }
                }

                PixelDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelText(release.sourceRepo.ifBlank { LauncherConfig.DEFAULT_GITHUB_REPO }, color = p.secondary, size = 5.4.sp)
                    if (release.hasApk) {
                        PixelChip(LauncherVersion.formatBytes(release.apkSizeBytes), color = p.textMuted, fontSize = 5.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pixelFrame(fill = Color(0xFF070C17), border = p.border, borderWidth = 1.5.dp, shadowOffset = 0.dp, showShadow = false)
                        .padding(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Text(
                            text = formattedNotes,
                            style = TextStyle(
                                fontFamily = BodyFont,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = p.text
                            )
                        )
                    }
                }

                if (activeDownload != null) {
                    val pct = (activeDownload.fraction * 100f).toInt()
                    PixelBar(
                        fraction = if (activeDownload.totalBytes > 0L) activeDownload.fraction else 0.5f,
                        fillColor = p.primary,
                        label = "${LauncherVersion.formatBytes(activeDownload.downloadedBytes)} / ${LauncherVersion.formatBytes(activeDownload.totalBytes)} ($pct%)",
                        height = 18.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PixelButton("CANCEL DOWNLOAD", fill = Color(0xFF6B1E2A), fontSize = 6.2.sp, minHeight = 48.dp, onClick = onCancelDownload, modifier = Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        when {
                            release.isDownloaded -> {
                                PixelButton("INSTALL APK", fill = p.gold, textColor = PixelInk, fontSize = 6.5.sp, minHeight = 48.dp, onClick = onInstall, modifier = Modifier.weight(1.2f))
                            }
                            release.hasApk -> {
                                PixelButton("GET APK", fill = p.primary, textColor = PixelInk, fontSize = 6.5.sp, minHeight = 48.dp, enabled = !offlineMode, onClick = onDownload, modifier = Modifier.weight(1.2f))
                            }
                        }
                        if (release.htmlUrl.isNotBlank()) {
                            PixelButton("OPEN WEB", fill = Color(0xFF27406B), fontSize = 6.2.sp, minHeight = 48.dp, onClick = onOpenBrowser, modifier = Modifier.weight(1f))
                        }
                        PixelButton("CLOSE", fill = Color(0xFF28324D), fontSize = 6.2.sp, minHeight = 48.dp, onClick = onClose, modifier = Modifier.weight(0.9f))
                    }
                }
            }
        }
    }
}

